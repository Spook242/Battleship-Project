package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.dto.PlayerScoreDTO;
import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.exception.MatchConflictException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.FinishReason;
import cat.itacademy.battleship_api.model.enums.MatchStatus;
import cat.itacademy.battleship_api.repository.MatchRepository;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

    @Mock
    private MatchRepository matchRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private BoardService boardService;
    @Mock
    private MatchEventPublisher eventPublisher;

    @InjectMocks
    private MatchService matchService;

    private Player player(Long id, String username) {
        return Player.builder().id(id).username(username).password("hashed").build();
    }

    private List<Ship> validFleet() {
        return List.of(
                Ship.builder().type("CARRIER").size(5).cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                Ship.builder().type("BATTLESHIP").size(4).cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().type("CRUISER").size(3).cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().type("SUBMARINE").size(3).cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().type("DESTROYER").size(2).cells(List.of("J9", "J10")).build()
        );
    }

    @Test
    void createMatch_ShouldCreateWaitingRoomWithValidRoomCode() {
        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(matchRepository.existsByRoomCode(anyString())).thenReturn(false);
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> {
            Match m = i.getArgument(0);
            m.setId("match-1");
            return m;
        });

        MatchResponse response = matchService.createMatch("Alice");

        assertEquals("match-1", response.id());
        assertEquals(MatchStatus.WAITING_FOR_OPPONENT, response.status());
        assertEquals("Alice", response.myUsername());
        assertNull(response.opponentUsername());
        assertTrue(response.roomCode().matches("^[A-Z2-9]{6}$"));
    }

    @Test
    void joinMatch_ShouldMoveMatchToSetup_ForValidGuest() {
        Match waiting = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.WAITING_FOR_OPPONENT)
                .player1Id(1L).player1Username("Alice")
                .player1Board(new Board()).player2Board(new Board()).build();

        when(playerRepository.findByUsername("Bob")).thenReturn(Optional.of(player(2L, "Bob")));
        when(matchRepository.findByRoomCode("K7P9QM")).thenReturn(Optional.of(waiting));
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        MatchResponse response = matchService.joinMatch("k7p9qm", "Bob");

        assertEquals(MatchStatus.SETUP, response.status());
        assertEquals("Bob", response.myUsername());
        assertEquals("Alice", response.opponentUsername());
        verify(eventPublisher).publishToPlayer(waiting, 1L, "OPPONENT_JOINED", "Bob");
    }

    @Test
    void joinMatch_ShouldRejectSelfJoinAndFullRoom() {
        Match waiting = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.WAITING_FOR_OPPONENT)
                .player1Id(1L).player1Username("Alice").build();
        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(matchRepository.findByRoomCode("K7P9QM")).thenReturn(Optional.of(waiting));

        assertThrows(InvalidGameActionException.class, () -> matchService.joinMatch("K7P9QM", "Alice"));

        Match full = Match.builder()
                .id("match-2").roomCode("FULL22").status(MatchStatus.PLAYING)
                .player1Id(1L).player2Id(2L).build();
        when(playerRepository.findByUsername("Carol")).thenReturn(Optional.of(player(3L, "Carol")));
        when(matchRepository.findByRoomCode("FULL22")).thenReturn(Optional.of(full));

        assertThrows(MatchConflictException.class, () -> matchService.joinMatch("FULL22", "Carol"));
    }

    @Test
    void placeFleetAndReady_ShouldStayInSetupUntilBothReadyAndRejectDuplicateReady() {
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.SETUP)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob").player2Board(new Board())
                .build();
        List<Ship> fleet = validFleet();

        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(playerRepository.findByUsername("Bob")).thenReturn(Optional.of(player(2L, "Bob")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(boardService.validateAndNormalizeFleet(fleet)).thenReturn(fleet);
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        MatchResponse afterAlice = matchService.placeFleetAndReady("match-1", fleet, "Alice");
        assertEquals(MatchStatus.SETUP, afterAlice.status());
        assertTrue(afterAlice.myReady());
        assertFalse(afterAlice.opponentReady());
        verify(eventPublisher).publishToPlayer(match, 2L, "OPPONENT_READY", "Alice");

        assertThrows(MatchConflictException.class, () -> matchService.placeFleetAndReady("match-1", fleet, "Alice"));

        MatchResponse afterBob = matchService.placeFleetAndReady("match-1", fleet, "Bob");
        assertEquals(MatchStatus.PLAYING, afterBob.status());
        assertTrue(afterBob.myReady());
        assertTrue(afterBob.opponentReady());
        assertFalse(afterBob.yourTurn());
        assertEquals(1L, match.getCurrentTurnPlayerId());
        assertNull(match.getExpiresAt());
        verify(eventPublisher).publishToBoth(match, "BATTLE_STARTED", "Bob");
    }

    @Test
    void fire_ShouldKeepTurnOnHit_SwitchOnMiss_AndRejectOutOfTurn() {
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob")
                .player2Board(Board.builder().ships(List.of(Ship.builder().size(2).cells(List.of("A1", "A2")).sunk(false).build())).build())
                .currentTurnPlayerId(1L)
                .build();

        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(playerRepository.findByUsername("Bob")).thenReturn(Optional.of(player(2L, "Bob")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        assertThrows(InvalidMoveException.class, () -> matchService.fire("match-1", "A1", "Bob"));

        when(boardService.processShot(match.getPlayer2Board(), "A1")).thenReturn(true);
        MatchResponse hitRes = matchService.fire("match-1", "A1", "Alice");
        assertTrue(hitRes.yourTurn());
        assertEquals(MatchStatus.PLAYING, hitRes.status());
        verify(eventPublisher).publishShot(match, "SHOT_FIRED", "Alice", "A1", true, false);

        when(boardService.processShot(match.getPlayer2Board(), "C3")).thenReturn(false);
        MatchResponse missRes = matchService.fire("match-1", "C3", "Alice");
        assertFalse(missRes.yourTurn());
        assertEquals(2L, match.getCurrentTurnPlayerId());
        verify(eventPublisher).publishShot(match, "SHOT_FIRED", "Alice", "C3", false, false);
    }

    @Test
    void fire_ShouldFinishMatch_WhenAllOpponentShipsSunk() {
        Ship sunkShip = Ship.builder().size(2).cells(List.of("A1", "A2")).hits(List.of("A1", "A2")).sunk(true).build();
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob")
                .player2Board(Board.builder().ships(List.of(sunkShip)).build())
                .currentTurnPlayerId(1L)
                .build();

        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(boardService.processShot(match.getPlayer2Board(), "A2")).thenReturn(true);
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        MatchResponse response = matchService.fire("match-1", "A2", "Alice");

        assertEquals(MatchStatus.FINISHED, response.status());
        assertEquals(Boolean.TRUE, response.youWon());
        assertEquals(FinishReason.ALL_SHIPS_SUNK, response.finishReason());
        assertNull(match.getCurrentTurnPlayerId());
        verify(eventPublisher).publishShot(match, "MATCH_FINISHED", "Alice", "A2", true, true);
    }

    @Test
    void surrender_ShouldAwardWinToOpponent() {
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob").player2Board(new Board())
                .currentTurnPlayerId(1L)
                .build();

        when(playerRepository.findByUsername("Bob")).thenReturn(Optional.of(player(2L, "Bob")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        MatchResponse response = matchService.surrender("match-1", "Bob");

        assertEquals(MatchStatus.FINISHED, response.status());
        assertEquals(Boolean.FALSE, response.youWon());
        assertEquals(FinishReason.SURRENDER, response.finishReason());
        assertEquals(1L, match.getWinnerPlayerId());
        verify(eventPublisher).publishToPlayer(match, 1L, "MATCH_FINISHED", "Bob");
    }

    @Test
    void nonParticipant_ShouldBeDeniedAccess() {
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player2Id(2L).build();

        when(playerRepository.findByUsername("Intruder")).thenReturn(Optional.of(player(99L, "Intruder")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));

        assertThrows(GameAccessDeniedException.class, () -> matchService.getMatch("match-1", "Intruder"));
        assertThrows(GameAccessDeniedException.class, () -> matchService.fire("match-1", "A1", "Intruder"));
        assertThrows(GameAccessDeniedException.class, () -> matchService.surrender("match-1", "Intruder"));
    }

    @Test
    void fireAndSurrender_ShouldRecordPvpWinAndLossStats() {
        Player alice = player(1L, "Alice");
        Player bob = player(2L, "Bob");
        Ship sunkShip = Ship.builder().size(2).cells(List.of("A1", "A2")).hits(List.of("A1", "A2")).sunk(true).build();
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob")
                .player2Board(Board.builder().ships(List.of(sunkShip)).build())
                .currentTurnPlayerId(1L)
                .build();

        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(alice));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(playerRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(boardService.processShot(match.getPlayer2Board(), "A2")).thenReturn(true);
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> i.getArgument(0));

        matchService.fire("match-1", "A2", "Alice");

        assertEquals(1, alice.getPvpGamesPlayed());
        assertEquals(1, alice.getPvpGamesWon());
        assertEquals(1, bob.getPvpGamesPlayed());
        assertEquals(0, bob.getPvpGamesWon());
    }

    @Test
    void getPvpRanking_ShouldReturnTopPlayersByPvpWins() {
        Player alice = Player.builder().id(1L).username("Alice").pvpGamesWon(5).build();
        Player bob = Player.builder().id(2L).username("Bob").pvpGamesWon(2).build();
        when(playerRepository.findTop10ByPvpGamesWonGreaterThanOrderByPvpGamesWonDesc(0))
                .thenReturn(List.of(alice, bob));

        List<PlayerScoreDTO> ranking = matchService.getPvpRanking();

        assertEquals(2, ranking.size());
        assertEquals(new PlayerScoreDTO("Alice", 5), ranking.get(0));
        assertEquals(new PlayerScoreDTO("Bob", 2), ranking.get(1));
    }

    @Test
    void rematch_ShouldCreateSwappedSetupMatchAndBeIdempotent() {
        Player alice = player(1L, "Alice");
        Player bob = player(2L, "Bob");
        Match finished = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.FINISHED)
                .player1Id(1L).player1Username("Alice").player1Board(new Board())
                .player2Id(2L).player2Username("Bob").player2Board(new Board())
                .build();

        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(alice));
        when(playerRepository.findByUsername("Bob")).thenReturn(Optional.of(bob));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(finished));
        when(matchRepository.existsByRoomCode(anyString())).thenReturn(false);
        when(matchRepository.save(any(Match.class))).thenAnswer(i -> {
            Match m = i.getArgument(0);
            if (m.getId() == null) m.setId("match-2");
            return m;
        });

        MatchResponse first = matchService.rematch("match-1", "Alice");
        assertEquals("match-2", first.id());
        assertEquals(MatchStatus.SETUP, first.status());
        assertEquals("match-2", finished.getRematchMatchId());
        verify(eventPublisher).publishRematch(eq("match-1"), any(Match.class), eq("Alice"));

        Match existing = Match.builder()
                .id("match-2").roomCode("R2M3T4").status(MatchStatus.SETUP)
                .player1Id(2L).player1Username("Bob").player1Board(new Board())
                .player2Id(1L).player2Username("Alice").player2Board(new Board())
                .build();
        when(matchRepository.findById("match-2")).thenReturn(Optional.of(existing));

        MatchResponse second = matchService.rematch("match-1", "Bob");
        assertEquals("match-2", second.id());
        verify(eventPublisher, times(1)).publishRematch(eq("match-1"), any(Match.class), anyString());
    }

    @Test
    void sendEmote_ShouldPublishAllowedEmoteAndRejectUnsupported() {
        Match match = Match.builder()
                .id("match-1").roomCode("K7P9QM").status(MatchStatus.PLAYING)
                .player1Id(1L).player2Id(2L).build();
        when(playerRepository.findByUsername("Alice")).thenReturn(Optional.of(player(1L, "Alice")));
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));

        matchService.sendEmote("match-1", "nice_shot", "Alice");
        verify(eventPublisher).publishEmote(match, "Alice", "NICE_SHOT");

        assertThrows(InvalidGameActionException.class, () -> matchService.sendEmote("match-1", "SPAM", "Alice"));
    }
}
