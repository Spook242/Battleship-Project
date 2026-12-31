package cat.itacademy.battleship_api.dto;

import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.enums.FinishReason;
import cat.itacademy.battleship_api.model.enums.MatchStatus;

import java.util.Objects;

public record MatchResponse(
        String id,
        String roomCode,
        MatchStatus status,
        String myUsername,
        String opponentUsername,
        boolean myReady,
        boolean opponentReady,
        boolean yourTurn,
        Boolean youWon,
        FinishReason finishReason,
        BoardResponse myBoard,
        BoardResponse opponentBoard
) {
    public static MatchResponse forPlayer(Match match, Long viewerPlayerId) {
        if (!match.isParticipant(viewerPlayerId)) {
            throw new GameAccessDeniedException("You are not a participant in this match");
        }

        boolean isP1 = match.isPlayer1(viewerPlayerId);
        boolean revealOpponent = match.getStatus() == MatchStatus.FINISHED;
        boolean yourTurn = match.getStatus() == MatchStatus.PLAYING
                && Objects.equals(match.getCurrentTurnPlayerId(), viewerPlayerId);
        Boolean youWon = match.getWinnerPlayerId() == null
                ? null
                : Objects.equals(match.getWinnerPlayerId(), viewerPlayerId);

        String myUsername = isP1 ? match.getPlayer1Username() : match.getPlayer2Username();
        String opponentUsername = isP1 ? match.getPlayer2Username() : match.getPlayer1Username();
        boolean myReady = isP1 ? match.isPlayer1Ready() : match.isPlayer2Ready();
        boolean opponentReady = isP1 ? match.isPlayer2Ready() : match.isPlayer1Ready();

        BoardResponse myBoard = BoardResponse.from(
                isP1 ? match.getPlayer1Board() : match.getPlayer2Board(), true);
        BoardResponse opponentBoard = BoardResponse.from(
                isP1 ? match.getPlayer2Board() : match.getPlayer1Board(), revealOpponent);

        return new MatchResponse(
                match.getId(),
                match.getRoomCode(),
                match.getStatus(),
                myUsername,
                opponentUsername,
                myReady,
                opponentReady,
                yourTurn,
                youWon,
                match.getFinishReason(),
                myBoard,
                opponentBoard
        );
    }
}
