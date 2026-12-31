package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.MatchEvent;
import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.model.Match;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class SseMatchEventPublisher implements MatchEventPublisher {

    private static final long EMITTER_TIMEOUT_MS = 0L;

    private final ConcurrentHashMap<String, ConcurrentHashMap<Long, SseEmitter>> emitters = new ConcurrentHashMap<>();

    protected SseEmitter createEmitter() {
        return new SseEmitter(EMITTER_TIMEOUT_MS);
    }

    @Override
    public SseEmitter subscribe(String matchId, Long playerId, MatchResponse initialState) {
        SseEmitter emitter = createEmitter();
        ConcurrentHashMap<Long, SseEmitter> matchEmitters = emitters.computeIfAbsent(matchId, k -> new ConcurrentHashMap<>());
        SseEmitter previous = matchEmitters.put(playerId, emitter);
        if (previous != null) {
            quietComplete(previous);
        }

        emitter.onCompletion(() -> removeEmitter(matchId, playerId, emitter));
        emitter.onTimeout(() -> removeEmitter(matchId, playerId, emitter));
        emitter.onError(ex -> removeEmitter(matchId, playerId, emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("CONNECTED")
                    .data(MatchEvent.state("CONNECTED", initialState, null)));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Failed to send initial CONNECTED event for match {} player {}: {}", matchId, playerId, ex.getMessage());
            removeEmitter(matchId, playerId, emitter);
            emitter.completeWithError(ex);
        }

        return emitter;
    }

    @Override
    public void publishToPlayer(Match match, Long playerId, String type, String actor) {
        if (playerId == null) {
            return;
        }
        send(match.getId(), playerId, type, MatchEvent.state(type, MatchResponse.forPlayer(match, playerId), actor));
    }

    @Override
    public void publishToBoth(Match match, String type, String actor) {
        publishToPlayer(match, match.getPlayer1Id(), type, actor);
        publishToPlayer(match, match.getPlayer2Id(), type, actor);
    }

    @Override
    public void publishShot(Match match, String type, String actor, String coordinate, boolean hit, boolean sunk) {
        if (match.getPlayer1Id() != null) {
            MatchEvent p1Event = MatchEvent.shot(type, MatchResponse.forPlayer(match, match.getPlayer1Id()), actor, coordinate, hit, sunk);
            send(match.getId(), match.getPlayer1Id(), type, p1Event);
        }
        if (match.getPlayer2Id() != null) {
            MatchEvent p2Event = MatchEvent.shot(type, MatchResponse.forPlayer(match, match.getPlayer2Id()), actor, coordinate, hit, sunk);
            send(match.getId(), match.getPlayer2Id(), type, p2Event);
        }
    }

    @Override
    public void publishRematch(String previousMatchId, Match newMatch, String actor) {
        if (newMatch.getPlayer1Id() != null) {
            send(previousMatchId, newMatch.getPlayer1Id(), "REMATCH_CREATED",
                    MatchEvent.state("REMATCH_CREATED", MatchResponse.forPlayer(newMatch, newMatch.getPlayer1Id()), actor));
        }
        if (newMatch.getPlayer2Id() != null) {
            send(previousMatchId, newMatch.getPlayer2Id(), "REMATCH_CREATED",
                    MatchEvent.state("REMATCH_CREATED", MatchResponse.forPlayer(newMatch, newMatch.getPlayer2Id()), actor));
        }
    }

    @Override
    public void publishEmote(Match match, String actor, String emote) {
        MatchEvent event = MatchEvent.emote(actor, emote);
        if (match.getPlayer1Id() != null) {
            send(match.getId(), match.getPlayer1Id(), "EMOTE", event);
        }
        if (match.getPlayer2Id() != null) {
            send(match.getId(), match.getPlayer2Id(), "EMOTE", event);
        }
    }

    @Scheduled(fixedRate = 25_000)
    public void sendHeartbeats() {
        emitters.forEach((matchId, matchEmitters) -> matchEmitters.forEach((playerId, emitter) -> {
            try {
                emitter.send(SseEmitter.event().name("HEARTBEAT").data("ping"));
            } catch (IOException | IllegalStateException ex) {
                log.debug("Removing dead SSE emitter for match {} player {}: {}", matchId, playerId, ex.getMessage());
                removeEmitter(matchId, playerId, emitter);
                quietComplete(emitter);
            }
        }));
    }

    private void send(String matchId, Long playerId, String eventName, MatchEvent event) {
        ConcurrentHashMap<Long, SseEmitter> matchEmitters = emitters.get(matchId);
        if (matchEmitters == null) {
            return;
        }
        SseEmitter emitter = matchEmitters.get(playerId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name(eventName).data(event));
        } catch (IOException | IllegalStateException ex) {
            log.debug("Removing failed SSE emitter for match {} player {}: {}", matchId, playerId, ex.getMessage());
            removeEmitter(matchId, playerId, emitter);
            quietComplete(emitter);
        }
    }

    private void removeEmitter(String matchId, Long playerId, SseEmitter emitter) {
        ConcurrentHashMap<Long, SseEmitter> matchEmitters = emitters.get(matchId);
        if (matchEmitters != null) {
            matchEmitters.remove(playerId, emitter);
            if (matchEmitters.isEmpty()) {
                emitters.remove(matchId, matchEmitters);
            }
        }
    }

    private void quietComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // Emitter was already completed or disconnected
        }
    }
}
