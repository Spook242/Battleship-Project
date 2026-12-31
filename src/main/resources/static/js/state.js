export const gameState = {

    gameId: null,
    isFinished: false,
    isRequestInFlight: false,
    currentTurn: null,
    username: "",
    token: null,
    mode: "CPU",
    matchId: null,
    roomCode: null,
    opponentUsername: null,
    pendingRoomCode: null,

    setup: {
        isActive: false,
        isHorizontal: true,
        shipsToPlace: [5, 4, 3, 3, 2],
        currentIndex: 0,
        myPlacedShips: []
    },

    saveSession(token, gameId, username) {
        this.token = token;
        this.gameId = gameId;
        this.username = username;
        localStorage.setItem("jwt_token", token);
    },

    reset() {
        this.gameId = null;
        this.isFinished = false;
        this.isRequestInFlight = false;
        this.currentTurn = null;
        this.token = null;
        this.mode = "CPU";
        this.matchId = null;
        this.roomCode = null;
        this.opponentUsername = null;

        this.setup.isActive = false;
        this.setup.isHorizontal = true;
        this.setup.currentIndex = 0;
        this.setup.myPlacedShips = [];
        this.setup.shipsToPlace = [5, 4, 3, 3, 2];
    },

    fullReset() {
        this.reset();
        this.username = "";
        this.pendingRoomCode = null;
        localStorage.removeItem("jwt_token");
    },

    getCurrentShipSize() {
        return this.setup.shipsToPlace[this.setup.currentIndex];
    },

    isSetupComplete() {
        return this.setup.currentIndex >= this.setup.shipsToPlace.length;
    },

    addPlacedShip(ship) {
        this.setup.myPlacedShips.push(ship);
        this.setup.currentIndex++;
    }
};