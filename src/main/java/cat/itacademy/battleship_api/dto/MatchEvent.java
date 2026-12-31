package cat.itacademy.battleship_api.dto;

public record MatchEvent(
        String type,
        MatchResponse match,
        String actor,
        String coordinate,
        Boolean hit,
        Boolean sunk,
        String message
) {
    public static MatchEvent state(String type, MatchResponse match, String actor) {
        return new MatchEvent(type, match, actor, null, null, null, null);
    }

    public static MatchEvent shot(String type, MatchResponse match, String actor, String coordinate, boolean hit, boolean sunk) {
        return new MatchEvent(type, match, actor, coordinate, hit, sunk, null);
    }

    public static MatchEvent emote(String actor, String emote) {
        return new MatchEvent("EMOTE", null, actor, null, null, null, emote);
    }
}
