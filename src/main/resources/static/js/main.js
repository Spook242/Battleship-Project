import { api } from './api.js';
import { audioManager } from './audio.js';
import { gameState } from './state.js';
import { uiManager } from './ui.js';
import { setupManager } from './setup.js';

let cpuTimer = null;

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

        await createGame(usernameInput);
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

        await createGame(usernameInput);
    } catch (error) {
        uiManager.showLoginError("⚠️ " + error.message + " ⚠️");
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
        console.error("Error al iniciar la batalla:", error);
    } finally {
        gameState.isRequestInFlight = false;
    }
}

async function fire(coordinate) {
    if (gameState.isFinished || gameState.isRequestInFlight || gameState.currentTurn !== "PLAYER") {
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
        console.error("Error disparando:", error);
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

async function showRanking() {
    uiManager.showRankingLoading();
    try {
        const ranking = await api.getRanking();
        uiManager.renderRankingList(ranking);
    } catch (error) {
        uiManager.showRankingError();
    }
}

function restartGame() {
    clearPendingTimers();
    setupManager.cancel();
    gameState.reset();

    audioManager.stopAllMusic();
    uiManager.stopConfetti();
    uiManager.stopVideo();

    createGame();
}

function exitToMenu() {
    clearPendingTimers();
    setupManager.cancel();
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
    document.getElementById("btn-ranking").addEventListener("click", showRanking);
    document.getElementById("btn-close-ranking").addEventListener("click", () => uiManager.closeRanking());
    document.getElementById("btn-new-game").addEventListener("click", restartGame);
    document.getElementById("btn-exit-game").addEventListener("click", exitToMenu);

    audioManager.playIntro();

    document.addEventListener('click', () => {
        const audio = document.getElementById("introAudio");
        if (audio && audio.paused) {
            audioManager.playIntro();
        }
    }, { once: true });
});
