export const uiManager = {

    showRadarAlert(title, message, duration = 4000) {
        const modal = document.getElementById('radar-alert-modal');
        const titleEl = document.getElementById('radar-alert-title');
        const textEl = document.getElementById('radar-alert-text');

        if (!modal || !titleEl || !textEl) {
            console.error("Radar modal elements not found in HTML");
            alert(`${title}\n\n${message}`);
            return;
        }

        titleEl.innerText = title;
        textEl.innerText = message;

        
        modal.classList.add('active');

        if (this.radarTimeout) clearTimeout(this.radarTimeout); 

        this.radarTimeout = setTimeout(() => {
            modal.classList.remove('active');
        }, duration);
    },

    showLoginError(message) {
        const errorMsg = document.getElementById("login-error");
        if (errorMsg) {
            errorMsg.innerText = message;
            errorMsg.style.display = "block";
        }
    },

    hideLoginError() {
        const errorMsg = document.getElementById("login-error");
        if (errorMsg) errorMsg.style.display = "none";
    },

    showInviteBanner(roomCode) {
        const banner = document.getElementById("invite-banner");
        if (banner) {
            banner.innerText = `🔗 ROOM INVITE: ${roomCode} — LOG IN TO JOIN!`;
            banner.style.display = "block";
        }
    },

    hideInviteBanner() {
        const banner = document.getElementById("invite-banner");
        if (banner) banner.style.display = "none";
    },

    showLobbyPanel(username) {
        document.getElementById("login-panel").style.display = "none";
        document.getElementById("game-panel").style.display = "none";
        document.getElementById("game-over-modal").style.display = "none";
        document.getElementById("full-screen-bg").style.display = "block";
        document.getElementById("game-title").style.display = "block";
        document.getElementById("lobby-panel").style.display = "flex";
        document.getElementById("lobby-modes").style.display = "flex";
        document.getElementById("waiting-room").style.display = "none";
        document.getElementById("lobby-greeting").innerText = `CAPTAIN ${username.toUpperCase()}`;
        this.setPvpControlsVisible(false);
        this.hideLobbyError();
    },

    showWaitingRoom(match) {
        document.getElementById("lobby-panel").style.display = "flex";
        document.getElementById("lobby-modes").style.display = "none";
        document.getElementById("waiting-room").style.display = "flex";
        document.getElementById("waiting-room-code").innerText = match.roomCode;
        document.getElementById("waiting-room-status").innerText = match.status === "SETUP"
            ? `Opponent joined: ${match.opponentUsername}! Match ready.`
            : "Waiting for opponent to join...";
        this.hideLobbyError();
    },

    showLobbyError(message) {
        const el = document.getElementById("lobby-error");
        if (el) { el.innerText = message; el.style.display = "block"; }
    },

    hideLobbyError() {
        const el = document.getElementById("lobby-error");
        if (el) el.style.display = "none";
    },

    showGamePanel() {
        document.getElementById("login-panel").style.display = "none";
        document.getElementById("lobby-panel").style.display = "none";
        document.getElementById("full-screen-bg").style.display = "none";
        document.getElementById("game-title").style.display = "none";
        document.getElementById("game-panel").style.display = "block";
        document.getElementById("game-over-modal").style.display = "none";
    },

    returnToMenu() {
        document.getElementById("game-over-modal").style.display = "none";
        document.getElementById("game-panel").style.display = "none";
        document.getElementById("lobby-panel").style.display = "none";

        document.getElementById("login-panel").style.display = "inline-flex";
        document.getElementById("full-screen-bg").style.display = "block";
        document.getElementById("game-title").style.display = "block";

        document.getElementById("username").value = "";
        document.getElementById("password").value = "";
        this.setPvpControlsVisible(false);
        this.hideLoginError();
        this.hideInviteBanner();
    },

    setRankingTab(mode) {
        const cpuTab = document.getElementById("tab-ranking-cpu");
        const pvpTab = document.getElementById("tab-ranking-pvp");
        if (cpuTab) cpuTab.classList.toggle("active", mode !== "PVP");
        if (pvpTab) pvpTab.classList.toggle("active", mode === "PVP");
    },

    setPvpControlsVisible(visible) {
        const surrenderBtn = document.getElementById("btn-surrender");
        const emoteBar = document.getElementById("pvp-emote-bar");
        if (surrenderBtn) surrenderBtn.style.display = visible ? "inline-block" : "none";
        if (emoteBar) emoteBar.style.display = visible ? "flex" : "none";
    },

    showEmoteToast(actor, emote) {
        const labels = {
            SALUTE: "🫡 Salute!",
            GOOD_LUCK: "🍀 Good luck!",
            NICE_SHOT: "🎯 Nice shot!",
            OOPS: "😱 Oops!",
            FIRE: "🔥 On fire!",
            GG: "🤝 Good game!"
        };
        const toast = document.getElementById("emote-toast");
        if (!toast) return;
        toast.innerText = `${actor}: ${labels[emote] || emote}`;
        toast.style.display = "block";
        if (this.emoteTimeout) clearTimeout(this.emoteTimeout);
        this.emoteTimeout = setTimeout(() => { toast.style.display = "none"; }, 2500);
    },

    updateStatusText(statusMessage, turnMessage) {
        document.getElementById("game-status").innerText = statusMessage;
        document.getElementById("turn-indicator").innerText = turnMessage;
    },

    updateBoard(elementId, boardData, isEnemy, onCellClick = null) {
        const boardElement = document.getElementById(elementId);
        boardElement.innerHTML = "";

        const corner = document.createElement("div");
        corner.className = "label-cell";
        boardElement.appendChild(corner);

        for (let i = 1; i <= 10; i++) {
            const label = document.createElement("div");
            label.className = "label-cell";
            label.innerText = i;
            boardElement.appendChild(label);
        }

        for (let r = 0; r < 10; r++) {
            const rowChar = String.fromCharCode(65 + r);

            const label = document.createElement("div");
            label.className = "label-cell";
            label.innerText = rowChar;
            boardElement.appendChild(label);

            for (let c = 0; c < 10; c++) {
                const cell = document.createElement("div");
                cell.className = "cell";
                const coord = rowChar + (c + 1);
                cell.dataset.coord = coord;

                const matchingShip = boardData.ships.find(ship => ship.cells.includes(coord));
                const isSunk = Boolean(matchingShip && matchingShip.sunk);

                if (matchingShip && (!isEnemy || isSunk)) {
                    cell.classList.add("ship");
                    if (isSunk) cell.classList.add("sunk");
                }

                if (boardData.shotsReceived.includes(coord)) {
                    const isHit = (boardData.hits && boardData.hits.includes(coord)) || Boolean(matchingShip);
                    if (isHit) {
                        cell.classList.add("ship", isSunk ? "skull-cell" : "hit");
                    } else {
                        cell.classList.add("water-shot");
                    }
                }

                if (isEnemy && onCellClick) {
                    cell.onclick = () => onCellClick(coord);
                }

                boardElement.appendChild(cell);
            }
        }
    },

    updateFleetStatusPanel(elementId, ships) {
        const container = document.getElementById(elementId);
        if (!container) return;

        container.innerHTML = "";

        const sortedShips = [...ships].sort((a, b) => b.size - a.size);

        sortedShips.forEach(ship => {
            const row = document.createElement("div");
            row.className = "ship-status-row";

            for (let i = 0; i < ship.size; i++) {
                const sq = document.createElement("div");
                sq.className = "status-sq";
                sq.classList.add(ship.sunk ? "sunk" : "alive");
                row.appendChild(sq);
            }
            container.appendChild(row);
        });
    },

    showExplosion(coordinate, boardId) {
        const board = document.getElementById(boardId);
        if (!board) return;
        const cell = board.querySelector(`.cell[data-coord="${coordinate}"]`);

        if (cell) {
            const explosionImg = document.createElement("img");
            explosionImg.src = "/images/explosion.png";
            explosionImg.style.position = "absolute";
            explosionImg.style.top = "0";
            explosionImg.style.left = "0";
            explosionImg.style.width = "100%";
            explosionImg.style.height = "100%";
            explosionImg.style.zIndex = "10";
            explosionImg.style.pointerEvents = "none";

            cell.style.position = "relative";
            cell.appendChild(explosionImg);

            setTimeout(() => {
                if (cell.contains(explosionImg)) cell.removeChild(explosionImg);
            }, 500);
        }
    },

    showShotMessage(text, type) {
        const msgDiv = document.getElementById("shot-message");
        if (!msgDiv) return;
        msgDiv.innerText = text;
        msgDiv.className = "shot-message msg-" + type;
        msgDiv.style.display = "block";
        if (this.shotMessageTimeout) clearTimeout(this.shotMessageTimeout);
        this.shotMessageTimeout = setTimeout(() => { msgDiv.style.display = "none"; }, 2500);
    },

    updateAlertPanel(panelId, coordinate, isHit, isEnemyTarget) {
        const panel = document.getElementById(panelId);
        if (!panel) return;

        if (isHit) {
            panel.innerHTML = `
                <div class="hit-text">${coordinate}</div>
                <img src="/images/explosion.png" class="hit-icon" alt="BOOM">
            `;
        } else {
            const textClass = isEnemyTarget ? "miss-text" : "cpu-miss-text";
            const iconClass = isEnemyTarget ? "miss-icon" : "cpu-miss-icon";

            panel.innerHTML = `
                <div class="${textClass}">${coordinate}</div>
                <img src="/images/agua_cartoon.png" class="${iconClass}" alt="Water Drop">
            `;
        }
    },

    clearAlertPanels() {
        document.getElementById("player-alert-panel").innerHTML = "";
        document.getElementById("cpu-alert-panel").innerHTML = "";
    },

    showGameOverModal(winner) {
        const modal = document.getElementById("game-over-modal");
        const resultVideo = document.getElementById("result-video");

        modal.style.display = "flex";
        resultVideo.muted = true;
        resultVideo.currentTime = 0;
        resultVideo.loop = true;

        if (winner === "PLAYER") {
            resultVideo.src = "/videos/you_win.mp4";
            resultVideo.style.border = "4px solid #f1c40f";
            this.launchConfetti();
        } else {
            resultVideo.src = "/videos/Video_You_Lose.mp4";
            resultVideo.style.border = "4px solid #8B0000";
        }

        resultVideo.play().catch(e => console.log("Error playing video:", e));
    },

    stopVideo() {
        const resultVideo = document.getElementById("result-video");
        if (resultVideo) {
            resultVideo.pause();
            resultVideo.currentTime = 0;
            resultVideo.src = "";
        }
    },

    showRankingLoading() {
        const modal = document.getElementById("ranking-modal");
        const list = document.getElementById("ranking-list");
        modal.style.display = "flex";
        list.innerHTML = "<p style='text-align:center'>📡 Intercepting communications...</p>";
    },

    showRankingError() {
        const list = document.getElementById("ranking-list");
        list.innerHTML = "<p style='text-align:center; color:red'>Error connecting to HQ ❌</p>";
    },

    renderRankingList(rankingData) {
        const list = document.getElementById("ranking-list");
        list.innerHTML = "";

        if (rankingData.length === 0) {
            list.innerHTML = "<p style='text-align:center'>No victories yet. Be the first! ⚓</p>";
            return;
        }

        rankingData.forEach((player, index) => {
            const medal = index === 0 ? "🥇" : index === 1 ? "🥈" : index === 2 ? "🥉" : `#${index + 1}`;
            const item = document.createElement("div");
            item.className = "ranking-item";
            const nameSpan = document.createElement("span");
            nameSpan.textContent = `${medal} ${player.username}`;

            const winsSpan = document.createElement("span");
            winsSpan.className = "wins-count";
            winsSpan.textContent = `${player.wins} 🏆`;

            item.append(nameSpan, winsSpan);
            list.appendChild(item);
        });
    },

    closeRanking() {
        document.getElementById("ranking-modal").style.display = "none";
    },

    launchConfetti() {
        window.confettiActive = true;
        (function frame() {
            if (!window.confettiActive) return;
            confetti({ particleCount: 7, angle: 60, spread: 55, origin: { x: 0 }, zIndex: 9999, colors: ['#27ae60', '#f1c40f', '#e74c3c'] });
            confetti({ particleCount: 7, angle: 120, spread: 55, origin: { x: 1 }, zIndex: 9999, colors: ['#27ae60', '#f1c40f', '#e74c3c'] });
            requestAnimationFrame(frame);
        }());
    },

    stopConfetti() {
        window.confettiActive = false;
        if(typeof confetti !== 'undefined') confetti.reset();
    }
}; 