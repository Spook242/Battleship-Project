package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.model.Match;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface MatchEventPublisher {
    SseEmitter subscribe(String matchId, Long playerId, MatchResponse initialState);

    void publishToPlayer(Match match, Long playerId, String type, String actor);

    void publishToBoth(Match match, String type, String actor);

    void publishShot(Match match, String type, String actor, String coordinate, boolean hit, boolean sunk);

    void publishRematch(String previousMatchId, Match newMatch, String actor);

    void publishEmote(Match match, String actor, String emote);
}
