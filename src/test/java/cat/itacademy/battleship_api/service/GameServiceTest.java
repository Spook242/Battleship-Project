package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.exception.PlayerNotFoundException;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.GameStatus;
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
}
