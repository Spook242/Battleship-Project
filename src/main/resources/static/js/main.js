import { api } from './api.js';
import { audioManager } from './audio.js';
import { gameState } from './state.js';
import { uiManager } from './ui.js';
import { setupManager } from './setup.js';
import { realtimeClient } from './realtime.js';

let cpuTimer = null;
let lastProcessedShotKey = null;

function clearPendingTimers() {
    if (cpuTimer !== null) {
        clearTimeout(cpuTimer);
        cpuTimer = null;
    }
}

async function loginUser() {
    const usernameInput = document.getElementById("username").value.trim();
    const passwordInput = document.getElementById("password").value.trim();

    if (!usernameInput || !passwordInput) {
        uiManager.showLoginError("⚠️ Please enter your nickname and password ⚠️");
        return;
    }

    uiManager.hideLoginError();

    try {
        const authResponse = await api.login(usernameInput, passwordInput);
        localStorage.setItem('jwt_token', authResponse.token);

        uiManager.showRadarAlert("LOGIN SUCCESSFUL", "Welcome back, Captain! Accessing command center...", 5000);
        audioManager.playSonar();

        await enterLobby(usernameInput, authResponse.token);
    } catch (error) {
        uiManager.showLoginError("⚠️ " + error.message + " ⚠️");
    }
}

async function registerUser() {
    const usernameInput = document.getElementById("username").value.trim();
    const passwordInput = document.getElementById("password").value.trim();

    if (!usernameInput || !passwordInput) {
        uiManager.showLoginError("⚠️ Please enter your nickname and password ⚠️");
        return;
    }

    uiManager.hideLoginError();

    try {
        const authResponse = await api.register(usernameInput, passwordInput);
        localStorage.setItem('jwt_token', authResponse.token);

        uiManager.showRadarAlert("NEW CAPTAIN REGISTERED", "Welcome aboard! Entering command center...", 5000);
        audioManager.playSonar();

        await enterLobby(usernameInput, authResponse.token);
    } catch (error) {
        uiManager.showLoginError("⚠️ " + error.message + " ⚠️");
    }
}

async function enterLobby(username, token) {
    gameState.token = token;
    gameState.username = username;
    uiManager.hideInviteBanner();

    if (window.location.search.includes("room=")) {
        window.history.replaceState({}, document.title, window.location.pathname);
    }

    const pendingCode = gameState.pendingRoomCode;
    gameState.pendingRoomCode = null;
    if (pendingCode) {
        uiManager.showLobbyPanel(username);
        await joinPvpRoom(pendingCode);
    } else {
        uiManager.showLobbyPanel(username);
    }
}

async function createPvpRoom() {
    uiManager.hideLobbyError();
    try {
        const token = gameState.token || localStorage.getItem('jwt_token');
        const match = await api.createMatch(token);
        gameState.token = token;
        gameState.mode = "PVP";
        gameState.matchId = match.id;
        gameState.roomCode = match.roomCode;
        gameState.opponentUsername = null;
        gameState.isFinished = false;
        lastProcessedShotKey = null;
        gameState.savePvpSession(match);
        uiManager.showWaitingRoom(match);
        realtimeClient.connect(match.id, token, handleMatchEvent);
    } catch (error) {
        uiManager.showLobbyError("⚠️ " + error.message);
    }
}

async function joinPvpRoom(rawCode) {
    const code = (rawCode || "").trim().toUpperCase();
    if (!/^[A-Z2-9]{6}$/.test(code)) {
        uiManager.showLobbyError("⚠️ Enter a valid 6-character room code.");
        return;
    }
    uiManager.hideLobbyError();
    try {
        const token = gameState.token || localStorage.getItem('jwt_token');
        const match = await api.joinMatch(code, token);
        gameState.token = token;
        gameState.mode = "PVP";
        gameState.matchId = match.id;
        gameState.roomCode = match.roomCode;
        gameState.opponentUsername = match.opponentUsername;
        gameState.isFinished = false;
        lastProcessedShotKey = null;
        gameState.savePvpSession(match);
        realtimeClient.connect(match.id, token, handleMatchEvent);
        if (match.status === "SETUP") {
            startPvpSetup(match);
        } else {
            uiManager.showWaitingRoom(match);
        }
    } catch (error) {
        uiManager.showLobbyError("⚠️ " + error.message);
    }
}

function startPvpSetup(match) {
    clearPendingTimers();
    gameState.mode = "PVP";
    gameState.matchId = match.id;
    gameState.roomCode = match.roomCode;
    gameState.opponentUsername = match.opponentUsername;
    gameState.isFinished = false;
    lastProcessedShotKey = null;

    audioManager.stopAllMusic();
    audioManager.playIntro();
    uiManager.showGamePanel();
    uiManager.setPvpControlsVisible(true);
    setupManager.start(handlePvpSetupComplete);

    if (match.opponentReady) {
        uiManager.updateStatusText(
            "OPPONENT READY! Place your fleet (Press 'R' to Rotate)",
            "Current Ship Size: " + gameState.getCurrentShipSize()
        );
    }
}

async function handlePvpSetupComplete(placedShips) {
    gameState.isRequestInFlight = true;
    try {
        const match = await api.readyMatch(gameState.matchId, placedShips, gameState.token);
        syncPvpMatch(match);
    } catch (error) {
        console.error("Error deploying PvP fleet:", error);
        uiManager.showRadarAlert("DEPLOYMENT ERROR", error.message, 4000);
    } finally {
        gameState.isRequestInFlight = false;
    }
}

function renderPvpBoards(match) {
    uiManager.updateBoard("player-board", match.myBoard, false);
    uiManager.updateBoard("cpu-board", match.opponentBoard, true, fire);
    uiManager.updateFleetStatusPanel("player-status-panel", match.myBoard.ships);
    uiManager.updateFleetStatusPanel("cpu-status-panel", match.opponentBoard.ships);
}

function syncPvpMatch(match) {
    if (!match) return;
    gameState.mode = "PVP";
    gameState.matchId = match.id;
    gameState.roomCode = match.roomCode;
    gameState.opponentUsername = match.opponentUsername || gameState.opponentUsername;
    const oppName = (gameState.opponentUsername || "OPPONENT").toUpperCase();

    if (match.status === "WAITING_FOR_OPPONENT") {
        uiManager.showWaitingRoom(match);
    } else if (match.status === "SETUP") {
        if (!match.myReady) {
            if (!gameState.setup.isActive) {
                startPvpSetup(match);
            } else if (match.opponentReady) {
                uiManager.updateStatusText(
                    `${oppName} IS READY! Place your fleet (Press 'R' to Rotate)`,
                    "Current Ship Size: " + gameState.getCurrentShipSize()
                );
            }
        } else {
            uiManager.showGamePanel();
            uiManager.setPvpControlsVisible(true);
            renderPvpBoards(match);
            document.getElementById("cpu-board").style.opacity = "0.5";
            uiManager.updateStatusText("FLEET DEPLOYED!", `WAITING FOR ${oppName}...`);
        }
    } else if (match.status === "PLAYING") {
        setupManager.cancel();
        uiManager.showGamePanel();
        uiManager.setPvpControlsVisible(true);
        document.getElementById("cpu-board").style.opacity = "1";
        gameState.currentTurn = match.yourTurn ? "PLAYER" : "OPPONENT";
        renderPvpBoards(match);
        uiManager.updateStatusText(
            match.yourTurn ? "WAITING FOR COORDINATES..." : `${oppName} IS AIMING...`,
            match.yourTurn ? "YOUR TURN... 🟢" : `${oppName}'S TURN... 🔴`
        );
    } else if (match.status === "FINISHED") {
        if (gameState.isFinished) return;
        setupManager.cancel();
        gameState.clearPvpSession();
        gameState.isFinished = true;
        gameState.currentTurn = null;
        uiManager.setPvpControlsVisible(false);
        uiManager.showGamePanel();
        document.getElementById("cpu-board").style.opacity = "1";
        renderPvpBoards(match);
        uiManager.updateStatusText("GAME OVER", "");
        audioManager.stopIntro();
        uiManager.showGameOverModal(match.youWon ? "PLAYER" : "CPU");
        if (match.youWon) audioManager.playWin();
        else audioManager.playLose();
    }
}

function applyShotFeedback(event) {
    if (!event.coordinate || !event.match) return;
    const myShots = event.match.myBoard.shotsReceived.length;
    const oppShots = event.match.opponentBoard.shotsReceived.length;
    const shotKey = `${event.actor}:${event.coordinate}:${myShots}:${oppShots}`;
    if (shotKey === lastProcessedShotKey) return;
    lastProcessedShotKey = shotKey;

    const isMyShot = event.actor === gameState.username;
    const boardId = isMyShot ? "cpu-board" : "player-board";
    const alertId = isMyShot ? "player-alert-panel" : "cpu-alert-panel";
    uiManager.updateAlertPanel(alertId, event.coordinate, event.hit, !isMyShot);

    if (event.hit) {
        audioManager.playBoom();
        uiManager.showExplosion(event.coordinate, boardId);
        if (event.sunk && event.match.status !== "FINISHED") {
            audioManager.playMayday();
            uiManager.showShotMessage(`${event.actor}: ${event.coordinate} HIT AND SUNK! ☠️`, "sunk");
        }
    } else {
        audioManager.playWater();
    }
}

function handleMatchEvent(event) {
    if (!event) return;

    if (event.type === "EMOTE") {
        uiManager.showEmoteToast(event.actor, event.message);
        return;
    }

    if (!event.match) return;

    if (event.type === "REMATCH_CREATED") {
        if (gameState.matchId === event.match.id && !gameState.isFinished) return;
        uiManager.stopConfetti();
        uiManager.stopVideo();
        gameState.savePvpSession(event.match);
        realtimeClient.connect(event.match.id, gameState.token || localStorage.getItem('jwt_token'), handleMatchEvent);
        startPvpSetup(event.match);
        return;
    }

    if (event.type === "OPPONENT_JOINED") {
        uiManager.showRadarAlert("OPPONENT JOINED", `${event.actor} entered the room! Deploy your fleet.`, 3500);
        audioManager.playSonar();
        startPvpSetup(event.match);
        return;
    }

    if (event.type === "BATTLE_STARTED") {
        audioManager.playSonar();
        syncPvpMatch(event.match);
        return;
    }

    if (event.type === "SHOT_FIRED") {
        syncPvpMatch(event.match);
        applyShotFeedback(event);
        return;
    }

    if (event.type === "MATCH_FINISHED") {
        const wasFinished = gameState.isFinished;
        syncPvpMatch(event.match);
        if (event.coordinate) {
            applyShotFeedback(event);
        } else if (!wasFinished) {
            uiManager.showRadarAlert("MATCH FINISHED", `${event.actor} surrendered.`, 4000);
        }
        return;
    }

    syncPvpMatch(event.match);
}

async function recoverPvpSession(savedToken, savedPvp) {
    try {
        const match = await api.getMatch(savedPvp.matchId, savedToken);
        if (match.status === "FINISHED" || match.status === "CANCELLED") {
            gameState.clearPvpSession();
            return;
        }
        gameState.token = savedToken;
        gameState.username = savedPvp.username || match.myUsername;
        gameState.mode = "PVP";
        gameState.matchId = match.id;
        gameState.roomCode = match.roomCode;
        gameState.opponentUsername = match.opponentUsername;
        gameState.isFinished = false;
        syncPvpMatch(match);
        realtimeClient.connect(match.id, savedToken, handleMatchEvent);
    } catch {
        gameState.clearPvpSession();
    }
}

async function copyInviteLink() {
    if (!gameState.roomCode) return;
    const url = `${window.location.origin}/?room=${gameState.roomCode}`;
    const btn = document.getElementById("btn-copy-invite");
    try {
        await navigator.clipboard.writeText(url);
        if (btn) {
            btn.innerText = "COPIED! ✅";
            setTimeout(() => { btn.innerText = "📋 COPY INVITE LINK"; }, 2000);
        }
    } catch {
        uiManager.showLobbyError(`Copy this link: ${url}`);
    }
}

async function createGame(authenticatedUsername) {
    clearPendingTimers();
    setupManager.cancel();
    uiManager.stopConfetti();
    audioManager.stopAllMusic();
    audioManager.playIntro();

    const usernameToUse = authenticatedUsername || gameState.username;
    const token = localStorage.getItem('jwt_token');

    if (!token) {
        uiManager.showLoginError("Authentication required. Please log in again.");
        return;
    }

    try {
        const game = await api.createGame(token);

        gameState.mode = "CPU";
        uiManager.setPvpControlsVisible(false);
        gameState.saveSession(token, game.id, usernameToUse);
        gameState.currentTurn = game.turn;

        uiManager.showGamePanel();

        if (game.status === "SETUP") {
            setupManager.start(handleSetupComplete);
        } else {
            refreshGameScreen(game);
            checkGameStatus(game);
        }
    } catch (error) {
        console.error(error);
        uiManager.showLoginError("Connection error with Headquarters 📡");
    }
}

async function handleSetupComplete(placedShips) {
    gameState.isRequestInFlight = true;
    try {
        const game = await api.startBattle(gameState.gameId, placedShips, gameState.token);
        gameState.currentTurn = game.turn;

        document.getElementById("cpu-board").style.opacity = "1";
        refreshGameScreen(game);
        checkGameStatus(game);
    } catch (error) {
        console.error("Error starting battle:", error);
    } finally {
        gameState.isRequestInFlight = false;
    }
}

async function fire(coordinate) {
    if (gameState.isFinished || gameState.isRequestInFlight || gameState.currentTurn !== "PLAYER") {
        return;
    }

    if (gameState.mode === "PVP") {
        gameState.isRequestInFlight = true;
        try {
            const match = await api.fireMatch(gameState.matchId, coordinate, gameState.token);
            audioManager.playShot();
            const isHit = match.opponentBoard.hits.includes(coordinate);
            const isSunk = match.opponentBoard.ships.some(ship => ship.sunk && ship.cells.includes(coordinate));
            syncPvpMatch(match);
            applyShotFeedback({ actor: gameState.username, coordinate, hit: isHit, sunk: isSunk, match });
        } catch (error) {
            console.error("Error firing PvP shot:", error);
        } finally {
            gameState.isRequestInFlight = false;
        }
        return;
    }

    gameState.isRequestInFlight = true;

    try {
        const game = await api.fire(gameState.gameId, coordinate, gameState.token);
        audioManager.playShot();
        gameState.currentTurn = game.turn;
        refreshGameScreen(game);

        const isHit = game.cpuBoard.hits.includes(coordinate);
        const isSunk = game.cpuBoard.ships.some(ship => ship.sunk && ship.cells.includes(coordinate));

        uiManager.updateAlertPanel("player-alert-panel", coordinate, isHit, false);

        if (isHit) {
            audioManager.playBoom();
            uiManager.showExplosion(coordinate, "cpu-board");

            if (isSunk && game.status !== "FINISHED") {
                audioManager.playMayday();
                uiManager.showShotMessage(`${coordinate} HIT AND SUNK! ☠️`, "sunk");
            }
        } else {
            audioManager.playWater();
        }

        checkGameStatus(game);
    } catch (error) {
        console.error("Error firing shot:", error);
    } finally {
        gameState.isRequestInFlight = false;
    }
}

async function playCpuTurn() {
    cpuTimer = null;
    if (gameState.isFinished || gameState.isRequestInFlight) {
        return;
    }

    gameState.isRequestInFlight = true;

    try {
        const game = await api.playCpuTurn(gameState.gameId, gameState.token);
        gameState.currentTurn = game.turn;
        refreshGameScreen(game);

        const shots = game.playerBoard.shotsReceived;
        let sunkInThisTurn = false;

        if (shots.length > 0) {
            const lastShot = shots[shots.length - 1];
            const isHit = game.playerBoard.ships.some(ship => ship.cells.includes(lastShot));
            sunkInThisTurn = game.playerBoard.ships.some(ship => ship.sunk && ship.cells.includes(lastShot));

            uiManager.updateAlertPanel("cpu-alert-panel", lastShot, isHit, true);

            if (isHit) {
                audioManager.playBoom();
                uiManager.showExplosion(lastShot, "player-board");

                if (sunkInThisTurn && game.status !== "FINISHED") {
                    audioManager.playMayday();
                    uiManager.showShotMessage(`CPU: ${lastShot} HIT AND SUNK! ☠️`, "sunk");
                }
            } else {
                audioManager.playWater();
            }
        }

        if (game.status === "FINISHED") {
            cpuTimer = setTimeout(() => { cpuTimer = null; checkGameStatus(game); }, 250);
        } else if (sunkInThisTurn) {
            cpuTimer = setTimeout(() => { cpuTimer = null; checkGameStatus(game); }, 1750);
        } else {
            checkGameStatus(game);
        }
    } catch (error) {
        console.error("Error CPU:", error);
    } finally {
        gameState.isRequestInFlight = false;
    }
}

function refreshGameScreen(game) {
    uiManager.updateBoard("player-board", game.playerBoard, false);
    uiManager.updateBoard("cpu-board", game.cpuBoard, true, fire);

    uiManager.updateFleetStatusPanel("player-status-panel", game.playerBoard.ships);
    uiManager.updateFleetStatusPanel("cpu-status-panel", game.cpuBoard.ships);
}

function checkGameStatus(game) {
    if (game.status === "FINISHED") {
        clearPendingTimers();
        gameState.isFinished = true;
        gameState.currentTurn = null;
        uiManager.updateStatusText("GAME OVER", "");
        audioManager.stopIntro();

        uiManager.showGameOverModal(game.winner);
        if (game.winner === "PLAYER") audioManager.playWin();
        else audioManager.playLose();

        return;
    }

    if (game.turn === "PLAYER") {
        uiManager.updateStatusText("WAITING FOR COORDINATES...", "PLAYER TURN... 🟢");
    } else {
        uiManager.updateStatusText("CALCULATING COORDINATES...", "CPU TURN... 🔴");
        clearPendingTimers();
        cpuTimer = setTimeout(playCpuTurn, 1250);
    }
}

async function showRanking(mode = "CPU") {
    uiManager.setRankingTab(mode);
    uiManager.showRankingLoading();
    try {
        const ranking = mode === "PVP" ? await api.getPvpRanking() : await api.getRanking();
        uiManager.renderRankingList(ranking);
    } catch (error) {
        uiManager.showRankingError();
    }
}

async function surrenderPvpMatch() {
    if (gameState.mode !== "PVP" || !gameState.matchId || gameState.isFinished) return;
    if (!window.confirm("Surrender this match?")) return;
    try {
        const match = await api.surrenderMatch(gameState.matchId, gameState.token || localStorage.getItem('jwt_token'));
        syncPvpMatch(match);
    } catch (error) {
        uiManager.showRadarAlert("ERROR", error.message, 3500);
    }
}

async function restartGame() {
    clearPendingTimers();
    setupManager.cancel();
    lastProcessedShotKey = null;

    audioManager.stopAllMusic();
    uiManager.stopConfetti();
    uiManager.stopVideo();

    if (gameState.mode === "PVP") {
        const savedUsername = gameState.username;
        const savedToken = gameState.token || localStorage.getItem('jwt_token');
        const finishedMatchId = gameState.matchId;

        if (finishedMatchId && savedToken) {
            try {
                const newMatch = await api.rematch(finishedMatchId, savedToken);
                gameState.savePvpSession(newMatch);
                realtimeClient.connect(newMatch.id, savedToken, handleMatchEvent);
                startPvpSetup(newMatch);
                return;
            } catch (error) {
                console.error("Error requesting rematch:", error);
            }
        }

        realtimeClient.disconnect();
        gameState.clearPvpSession();
        gameState.reset();
        gameState.username = savedUsername;
        gameState.token = savedToken;
        uiManager.showLobbyPanel(savedUsername);
        audioManager.playIntro();
        return;
    }

    realtimeClient.disconnect();
    gameState.clearPvpSession();
    gameState.reset();
    createGame();
}

function exitToMenu() {
    clearPendingTimers();
    setupManager.cancel();
    realtimeClient.disconnect();
    lastProcessedShotKey = null;
    gameState.fullReset();

    audioManager.stopAllMusic();
    uiManager.stopConfetti();
    uiManager.stopVideo();

    uiManager.returnToMenu();
    audioManager.playIntro();
}

document.addEventListener('DOMContentLoaded', () => {
    document.getElementById("login-form").addEventListener("submit", (e) => {
        e.preventDefault();
        loginUser();
    });
    document.getElementById("btn-register").addEventListener("click", registerUser);
    document.getElementById("btn-ranking").addEventListener("click", () => showRanking("CPU"));
    document.getElementById("tab-ranking-cpu").addEventListener("click", () => showRanking("CPU"));
    document.getElementById("tab-ranking-pvp").addEventListener("click", () => showRanking("PVP"));
    document.getElementById("btn-close-ranking").addEventListener("click", () => uiManager.closeRanking());
    document.getElementById("btn-new-game").addEventListener("click", restartGame);
    document.getElementById("btn-exit-game").addEventListener("click", exitToMenu);
    document.getElementById("btn-surrender").addEventListener("click", surrenderPvpMatch);
    document.querySelectorAll(".emote-btn").forEach(btn => {
        btn.addEventListener("click", () => {
            if (gameState.mode === "PVP" && gameState.matchId) {
                api.sendEmote(gameState.matchId, btn.dataset.emote, gameState.token || localStorage.getItem('jwt_token'))
                    .catch(err => console.error("Error sending emote:", err));
            }
        });
    });

    document.getElementById("btn-play-cpu").addEventListener("click", () => createGame(gameState.username));
    document.getElementById("btn-create-room").addEventListener("click", createPvpRoom);
    document.getElementById("join-room-form").addEventListener("submit", (e) => {
        e.preventDefault();
        joinPvpRoom(document.getElementById("room-code-input").value);
    });
    document.getElementById("btn-copy-invite").addEventListener("click", copyInviteLink);
    document.getElementById("btn-leave-room").addEventListener("click", () => {
        realtimeClient.disconnect();
        gameState.clearPvpSession();
        uiManager.showLobbyPanel(gameState.username);
    });
    document.getElementById("btn-lobby-ranking").addEventListener("click", () => showRanking("CPU"));
    document.getElementById("btn-logout").addEventListener("click", exitToMenu);

    const roomParam = (new URLSearchParams(window.location.search).get("room") || "").trim().toUpperCase();
    if (/^[A-Z2-9]{6}$/.test(roomParam)) {
        gameState.pendingRoomCode = roomParam;
        document.getElementById("room-code-input").value = roomParam;
        uiManager.showInviteBanner(roomParam);
    } else {
        const savedToken = localStorage.getItem("jwt_token");
        const savedPvp = gameState.loadPvpSession();
        if (savedToken && savedPvp && savedPvp.matchId) {
            recoverPvpSession(savedToken, savedPvp);
        }
    }

    audioManager.playIntro();

    document.addEventListener('click', () => {
        const audio = document.getElementById("introAudio");
        if (audio && audio.paused) {
            audioManager.playIntro();
        }
    }, { once: true });
});
