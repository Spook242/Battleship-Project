package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.PlayerScoreDTO;
import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.exception.PlayerNotFoundException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.GameStatus;
import cat.itacademy.battleship_api.model.enums.PlayerTurn;
import cat.itacademy.battleship_api.repository.GameRepository;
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
class GameServiceTest {

    @Mock
    private GameRepository gameRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private BoardService boardService;
    @Mock
    private BattleshipAiService aiService;

    @InjectMocks
    private GameService gameService;

    @Test
    void startNewGame_ShouldCreateGameInSetup_WhenPlayerExists() {
        String username = "CapitanJack";
        Player player = Player.builder().id(1L).username(username).password("hashed").build();

        when(playerRepository.findByUsername(username)).thenReturn(Optional.of(player));
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> {
            Game g = i.getArgument(0);
            g.setId("mongo-id-123");
            return g;
        });

        Game newGame = gameService.startNewGame(username);

        assertNotNull(newGame);
        assertEquals(GameStatus.SETUP, newGame.getStatus());
        assertEquals("mongo-id-123", newGame.getId());
        assertEquals(1L, newGame.getPlayerId());

        verify(boardService).placeShipsRandomly(newGame.getCpuBoard());
        verify(gameRepository).save(any(Game.class));
    }

    @Test
    void startNewGame_ShouldThrowPlayerNotFound_WhenPlayerDoesNotExist() {
        when(playerRepository.findByUsername("Ghost")).thenReturn(Optional.empty());

        assertThrows(PlayerNotFoundException.class, () -> gameService.startNewGame("Ghost"));
        verify(playerRepository, never()).save(any(Player.class));
        verify(gameRepository, never()).save(any(Game.class));
    }

    @Test
    void startBattle_ShouldThrowAccessDenied_WhenPlayerDoesNotOwnGame() {
        Player intruder = Player.builder().id(2L).username("Intruder").password("hashed").build();
        Game otherPlayersGame = Game.builder().id("game-1").playerId(1L).status(GameStatus.SETUP).build();

        when(playerRepository.findByUsername("Intruder")).thenReturn(Optional.of(intruder));
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(otherPlayersGame));

        assertThrows(GameAccessDeniedException.class,
                () -> gameService.startBattle("game-1", List.of(Ship.builder().build()), "Intruder"));
        verify(gameRepository, never()).save(any(Game.class));
    }

    @Test
    void playerMove_ShouldThrowAccessDenied_WhenPlayerDoesNotOwnGame() {
        Player intruder = Player.builder().id(2L).username("Intruder").password("hashed").build();
        Game otherPlayersGame = Game.builder().id("game-1").playerId(1L).status(GameStatus.PLAYING).build();

        when(playerRepository.findByUsername("Intruder")).thenReturn(Optional.of(intruder));
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(otherPlayersGame));

        assertThrows(GameAccessDeniedException.class,
                () -> gameService.playerMove("game-1", "A1", "Intruder"));
        verify(boardService, never()).processShot(any(), any());
    }

    @Test
    void playCpuTurn_ShouldThrowAccessDenied_WhenPlayerDoesNotOwnGame() {
        Player intruder = Player.builder().id(2L).username("Intruder").password("hashed").build();
        Game otherPlayersGame = Game.builder().id("game-1").playerId(1L).status(GameStatus.PLAYING).build();

        when(playerRepository.findByUsername("Intruder")).thenReturn(Optional.of(intruder));
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(otherPlayersGame));

        assertThrows(GameAccessDeniedException.class,
                () -> gameService.playCpuTurn("game-1", "Intruder"));
        verify(aiService, never()).calculateCpuTarget(any());
    }

    @Test
    void playerMove_ShouldFinishGameAndIncrementWinStats_WhenCpuFleetIsSunk() {
        Player player = Player.builder().id(1L).username("Capitan").password("hashed").gamesPlayed(2).gamesWon(1).build();
        Ship sunkCpuShip = Ship.builder().size(2).cells(List.of("A1", "A2")).hits(List.of("A1", "A2")).sunk(true).build();
        Ship alivePlayerShip = Ship.builder().size(2).cells(List.of("B1", "B2")).sunk(false).build();
        Game game = Game.builder()
                .id("game-win")
                .playerId(1L)
                .status(GameStatus.PLAYING)
                .turn(PlayerTurn.PLAYER)
                .playerBoard(Board.builder().ships(List.of(alivePlayerShip)).build())
                .cpuBoard(Board.builder().ships(List.of(sunkCpuShip)).build())
                .build();

        when(playerRepository.findByUsername("Capitan")).thenReturn(Optional.of(player));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(gameRepository.findById("game-win")).thenReturn(Optional.of(game));
        when(boardService.processShot(game.getCpuBoard(), "A2")).thenReturn(true);
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> i.getArgument(0));

        Game result = gameService.playerMove("game-win", "A2", "Capitan");

        assertEquals(GameStatus.FINISHED, result.getStatus());
        assertEquals(PlayerTurn.PLAYER, result.getWinner());
        assertEquals(3, player.getGamesPlayed());
        assertEquals(2, player.getGamesWon());
        verify(playerRepository).save(player);
    }

    @Test
    void playCpuTurn_ShouldFinishGameAndIncrementOnlyGamesPlayed_WhenPlayerFleetIsSunk() {
        Player player = Player.builder().id(1L).username("Capitan").password("hashed").gamesPlayed(2).gamesWon(1).build();
        Ship aliveCpuShip = Ship.builder().size(2).cells(List.of("A1", "A2")).sunk(false).build();
        Ship sunkPlayerShip = Ship.builder().size(2).cells(List.of("B1", "B2")).hits(List.of("B1", "B2")).sunk(true).build();
        Game game = Game.builder()
                .id("game-lose")
                .playerId(1L)
                .status(GameStatus.PLAYING)
                .turn(PlayerTurn.CPU)
                .playerBoard(Board.builder().ships(List.of(sunkPlayerShip)).build())
                .cpuBoard(Board.builder().ships(List.of(aliveCpuShip)).build())
                .build();

        when(playerRepository.findByUsername("Capitan")).thenReturn(Optional.of(player));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(gameRepository.findById("game-lose")).thenReturn(Optional.of(game));
        when(aiService.calculateCpuTarget(game.getPlayerBoard())).thenReturn("B2");
        when(boardService.processShot(game.getPlayerBoard(), "B2")).thenReturn(true);
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> i.getArgument(0));

        Game result = gameService.playCpuTurn("game-lose", "Capitan");

        assertEquals(GameStatus.FINISHED, result.getStatus());
        assertEquals(PlayerTurn.CPU, result.getWinner());
        assertEquals(3, player.getGamesPlayed());
        assertEquals(1, player.getGamesWon());
        verify(playerRepository).save(player);
    }

    @Test
    void getRanking_ShouldUseSinglePlayerRepositoryQueryWithoutNPlusOne() {
        Player p1 = Player.builder().username("Ace").gamesWon(5).build();
        Player p2 = Player.builder().username("Rookie").gamesWon(2).build();
        when(playerRepository.findTop10ByGamesWonGreaterThanOrderByGamesWonDesc(0))
                .thenReturn(List.of(p1, p2));

        List<PlayerScoreDTO> ranking = gameService.getRanking();

        assertEquals(2, ranking.size());
        assertEquals("Ace", ranking.get(0).username());
        assertEquals(5L, ranking.get(0).wins());
        assertEquals("Rookie", ranking.get(1).username());
        assertEquals(2L, ranking.get(1).wins());
        verifyNoInteractions(gameRepository);
    }

    @Test
    void getGame_ShouldReturnGameForOwnerAndDenyIntruder() {
        Player owner = Player.builder().id(1L).username("Capitan").password("hashed").build();
        Player intruder = Player.builder().id(2L).username("Intruder").password("hashed").build();
        Game game = Game.builder().id("game-1").playerId(1L).status(GameStatus.PLAYING).build();

        when(playerRepository.findByUsername("Capitan")).thenReturn(Optional.of(owner));
        when(playerRepository.findByUsername("Intruder")).thenReturn(Optional.of(intruder));
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(game));

        assertEquals("game-1", gameService.getGame("game-1", "Capitan").getId());
        assertThrows(GameAccessDeniedException.class, () -> gameService.getGame("game-1", "Intruder"));
    }
}
