import { api } from './api.js';

const MATCH_EVENT_TYPES = [
    "CONNECTED",
    "OPPONENT_JOINED",
    "OPPONENT_READY",
    "BATTLE_STARTED",
    "SHOT_FIRED",
    "MATCH_FINISHED",
    "REMATCH_CREATED",
    "EMOTE"
];

export const realtimeClient = {
    eventSource: null,
    reconnectTimer: null,
    attempts: 0,
    active: false,
    currentMatchId: null,
    currentToken: null,
    onEventCallback: null,

    async connect(matchId, token, onEvent) {
        this.disconnect();
        this.active = true;
        this.currentMatchId = matchId;
        this.currentToken = token;
        this.onEventCallback = onEvent;
        this.attempts = 0;

        try {
            await this._open();
        } catch (err) {
            console.error("Failed to open SSE stream:", err);
            this._scheduleReconnect();
        }
    },

    async _open() {
        if (!this.active) return;

        const { ticket } = await api.issueStreamTicket(this.currentMatchId, this.currentToken);
        if (!this.active) return;

        const url = `/api/v1/matches/${encodeURIComponent(this.currentMatchId)}/events?ticket=${encodeURIComponent(ticket)}`;
        const es = new EventSource(url);
        this.eventSource = es;

        MATCH_EVENT_TYPES.forEach(type => {
            es.addEventListener(type, (e) => {
                this.attempts = 0;
                try {
                    const payload = JSON.parse(e.data);
                    if (this.onEventCallback) this.onEventCallback(payload);
                } catch (err) {
                    console.error("SSE parse error:", err);
                }
            });
        });

        es.addEventListener("HEARTBEAT", () => {
            this.attempts = 0;
        });

        es.onerror = () => {
            this._closeSource();
            this._scheduleReconnect();
        };
    },

    _scheduleReconnect() {
        if (!this.active) return;
        const delay = Math.min(1000 * Math.pow(2, this.attempts), 15000);
        this.attempts++;
        this.reconnectTimer = setTimeout(() => {
            this._open().catch(() => this._scheduleReconnect());
        }, delay);
    },

    _closeSource() {
        if (this.eventSource) {
            this.eventSource.close();
            this.eventSource = null;
        }
    },

    disconnect() {
        this.active = false;
        if (this.reconnectTimer !== null) {
            clearTimeout(this.reconnectTimer);
            this.reconnectTimer = null;
        }
        this._closeSource();
        this.currentMatchId = null;
        this.currentToken = null;
        this.onEventCallback = null;
    }
};
