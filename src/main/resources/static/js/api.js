const API_URL = "/api/v1/games";
const AUTH_URL = "/api/v1/auth";
const MATCH_URL = "/api/v1/matches";

async function parseErrorMessage(response, fallback) {
    try {
        const errorData = await response.json();
        return errorData.message || fallback;
    } catch {
        return fallback;
    }
}

export const api = {

    async register(username, password) {
        const response = await fetch(`${AUTH_URL}/register`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ username, password })
        });

        if (!response.ok) {
            throw new Error(await parseErrorMessage(response, "Register error."));
        }
        return await response.json();
    },

    async login(username, password) {
        const response = await fetch(`${AUTH_URL}/login`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ username, password })
        });

        if (!response.ok) {
            throw new Error(await parseErrorMessage(response, "Incorrect credentials"));
        }
        return await response.json();
    },

    async createGame(token) {
        const response = await fetch(`${API_URL}/new`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            }
        });

        if (!response.ok) throw new Error("Error creating game.");
        return await response.json();
    },

    async startBattle(gameId, ships, token) {
        const response = await fetch(`${API_URL}/${gameId}/start-battle`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify(ships)
        });

        if (!response.ok) throw new Error("Error starting battle.");
        return await response.json();
    },

    async fire(gameId, coordinate, token) {
        const response = await fetch(`${API_URL}/${gameId}/fire`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            },
            body: JSON.stringify({ coordinate })
        });

        if (!response.ok) throw new Error("Error registering the shot.");
        return await response.json();
    },

    async playCpuTurn(gameId, token) {
        const response = await fetch(`${API_URL}/${gameId}/cpu-turn`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Authorization": "Bearer " + token
            }
        });

        if (!response.ok) throw new Error("Error executing CPU turn.");
        return await response.json();
    },

    async getGame(gameId, token) {
        const response = await fetch(`${API_URL}/${gameId}`, {
            headers: {
                "Authorization": "Bearer " + token
            }
        });

        if (!response.ok) throw new Error("Error loading game.");
        return await response.json();
    },

    async getRanking() {
        const response = await fetch(`${API_URL}/ranking`);

        if (!response.ok) throw new Error("Error obtaining ranking.");
        return await response.json();
    },

    async createMatch(token) {
        const response = await fetch(MATCH_URL, {
            method: "POST",
            headers: { "Authorization": "Bearer " + token }
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error creating room."));
        return await response.json();
    },

    async joinMatch(roomCode, token) {
        const response = await fetch(`${MATCH_URL}/join`, {
            method: "POST",
            headers: { "Content-Type": "application/json", "Authorization": "Bearer " + token },
            body: JSON.stringify({ roomCode })
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error joining room."));
        return await response.json();
    },

    async getMatch(matchId, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}`, {
            headers: { "Authorization": "Bearer " + token }
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error loading match."));
        return await response.json();
    },

    async readyMatch(matchId, ships, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/ready`, {
            method: "POST",
            headers: { "Content-Type": "application/json", "Authorization": "Bearer " + token },
            body: JSON.stringify(ships)
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error deploying fleet."));
        return await response.json();
    },

    async fireMatch(matchId, coordinate, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/fire`, {
            method: "POST",
            headers: { "Content-Type": "application/json", "Authorization": "Bearer " + token },
            body: JSON.stringify({ coordinate })
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error firing shot."));
        return await response.json();
    },

    async issueStreamTicket(matchId, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/stream-ticket`, {
            method: "POST",
            headers: { "Authorization": "Bearer " + token }
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error opening real-time stream."));
        return await response.json();
    },

    async getPvpRanking() {
        const response = await fetch(`${MATCH_URL}/ranking`);
        if (!response.ok) throw new Error("Error obtaining PvP ranking.");
        return await response.json();
    },

    async surrenderMatch(matchId, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/surrender`, {
            method: "POST",
            headers: { "Authorization": "Bearer " + token }
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error surrendering match."));
        return await response.json();
    },

    async rematch(matchId, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/rematch`, {
            method: "POST",
            headers: { "Authorization": "Bearer " + token }
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error creating rematch."));
        return await response.json();
    },

    async sendEmote(matchId, emote, token) {
        const response = await fetch(`${MATCH_URL}/${matchId}/emote`, {
            method: "POST",
            headers: { "Content-Type": "application/json", "Authorization": "Bearer " + token },
            body: JSON.stringify({ emote })
        });
        if (!response.ok) throw new Error(await parseErrorMessage(response, "Error sending emote."));
    }
};