package cat.itacademy.battleship_api.dto;

import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.FinishReason;
import cat.itacademy.battleship_api.model.enums.MatchStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MatchResponseTest {

    private Match samplePlayingMatch() {
        Ship p1Ship = Ship.builder()
                .type("DESTROYER")
                .size(2)
                .cells(List.of("A1", "A2"))
                .hits(List.of("A1"))
                .sunk(false)
                .build();
        Ship p2Ship = Ship.builder()
                .type("CRUISER")
                .size(3)
                .cells(List.of("B1", "B2", "B3"))
                .hits(List.of("B2"))
                .sunk(false)
                .build();

        return Match.builder()
                .id("match-1")
                .roomCode("K7P9QM")
                .status(MatchStatus.PLAYING)
                .player1Id(1L)
                .player1Username("Alice")
                .player1Ready(true)
                .player1Board(Board.builder().ships(List.of(p1Ship)).shotsReceived(List.of("A1")).build())
                .player2Id(2L)
                .player2Username("Bob")
                .player2Ready(true)
                .player2Board(Board.builder().ships(List.of(p2Ship)).shotsReceived(List.of("B2")).build())
                .currentTurnPlayerId(1L)
                .build();
    }

    @Test
    void forPlayer_ShouldExposeOwnBoardAndMaskOpponentBoard_ForPlayer1() {
        Match match = samplePlayingMatch();

        MatchResponse response = MatchResponse.forPlayer(match, 1L);

        assertEquals("match-1", response.id());
        assertEquals("K7P9QM", response.roomCode());
        assertEquals(MatchStatus.PLAYING, response.status());
        assertEquals("Alice", response.myUsername());
        assertEquals("Bob", response.opponentUsername());
        assertTrue(response.myReady());
        assertTrue(response.opponentReady());
        assertTrue(response.yourTurn());
        assertNull(response.youWon());
        assertNull(response.finishReason());

        assertEquals(List.of("A1", "A2"), response.myBoard().ships().get(0).cells());
        assertTrue(response.opponentBoard().ships().get(0).cells().isEmpty());
        assertTrue(response.opponentBoard().ships().get(0).hits().isEmpty());
        assertEquals(List.of("B2"), response.opponentBoard().hits());
    }

    @Test
    void forPlayer_ShouldReturnSymmetricView_ForPlayer2() {
        Match match = samplePlayingMatch();

        MatchResponse response = MatchResponse.forPlayer(match, 2L);

        assertEquals("Bob", response.myUsername());
        assertEquals("Alice", response.opponentUsername());
        assertFalse(response.yourTurn());
        assertNull(response.youWon());

        assertEquals(List.of("B1", "B2", "B3"), response.myBoard().ships().get(0).cells());
        assertTrue(response.opponentBoard().ships().get(0).cells().isEmpty());
        assertTrue(response.opponentBoard().ships().get(0).hits().isEmpty());
        assertEquals(List.of("A1"), response.opponentBoard().hits());
    }

    @Test
    void forPlayer_ShouldRevealOpponentBoardAndSetYouWon_WhenFinished() {
        Match match = samplePlayingMatch();
        match.setStatus(MatchStatus.FINISHED);
        match.setWinnerPlayerId(1L);
        match.setFinishReason(FinishReason.ALL_SHIPS_SUNK);

        MatchResponse p1View = MatchResponse.forPlayer(match, 1L);
        assertEquals(Boolean.TRUE, p1View.youWon());
        assertEquals(FinishReason.ALL_SHIPS_SUNK, p1View.finishReason());
        assertEquals(List.of("B1", "B2", "B3"), p1View.opponentBoard().ships().get(0).cells());
        assertFalse(p1View.yourTurn());

        MatchResponse p2View = MatchResponse.forPlayer(match, 2L);
        assertEquals(Boolean.FALSE, p2View.youWon());
        assertEquals(FinishReason.ALL_SHIPS_SUNK, p2View.finishReason());
        assertEquals(List.of("A1", "A2"), p2View.opponentBoard().ships().get(0).cells());
    }

    @Test
    void forPlayer_ShouldThrowAccessDenied_ForNonParticipant() {
        Match match = samplePlayingMatch();

        assertThrows(GameAccessDeniedException.class, () -> MatchResponse.forPlayer(match, 99L));
    }

    @Test
    void matchHelpers_ShouldWorkCorrectly() {
        Match match = samplePlayingMatch();

        assertTrue(match.isParticipant(1L));
        assertTrue(match.isParticipant(2L));
        assertFalse(match.isParticipant(99L));
        assertFalse(match.isParticipant(null));

        assertEquals(2L, match.getOpponentId(1L));
        assertEquals(1L, match.getOpponentId(2L));
        assertThrows(IllegalArgumentException.class, () -> match.getOpponentId(99L));

        assertTrue(match.areBothPlayersReady());
        match.setPlayer2Ready(false);
        assertFalse(match.areBothPlayersReady());
    }
}
