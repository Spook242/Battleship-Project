package cat.itacademy.battleship_api.controller;

import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.GameStatus;
import cat.itacademy.battleship_api.security.JwtService;
import cat.itacademy.battleship_api.service.GameService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GameController.class)
@AutoConfigureMockMvc(addFilters = false)
class GameControllerTest {

    private static final String USERNAME = "Player1";
    private static final Authentication AUTH =
            new UsernamePasswordAuthenticationToken(USERNAME, null, Collections.emptyList());

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GameService gameService;

    @MockBean
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void startGame_ShouldReturnCreatedGame_ForAuthenticatedUser() throws Exception {
        Game mockGame = new Game();
        mockGame.setId("game-abc-123");
        mockGame.setPlayerId(1L);

        when(gameService.startNewGame(eq(USERNAME))).thenReturn(mockGame);

        mockMvc.perform(post("/api/v1/games/new")
                        .principal(AUTH))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("game-abc-123"))
                .andExpect(jsonPath("$.playerId").value(1));
    }

    @Test
    void getGame_ShouldReturnMaskedGame_ForAuthenticatedOwner() throws Exception {
        Game mockGame = Game.builder()
                .id("game-abc-123")
                .playerId(1L)
                .status(GameStatus.PLAYING)
                .cpuBoard(Board.builder()
                        .ships(List.of(Ship.builder().size(2).cells(List.of("A1", "A2")).sunk(false).build()))
                        .build())
                .build();

        when(gameService.getGame(eq("game-abc-123"), eq(USERNAME))).thenReturn(mockGame);

        mockMvc.perform(get("/api/v1/games/{gameId}", "game-abc-123")
                        .principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("game-abc-123"))
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells").isEmpty());
    }

    @Test
    void fire_ShouldMaskUnsunkEnemyShipsAndExposeHits() throws Exception {
        String gameId = "game-abc-123";
        FireRequest request = new FireRequest("A5");

        Ship floatingEnemyShip = Ship.builder()
                .type("Destroyer")
                .size(2)
                .cells(List.of("A5", "A6"))
                .hits(List.of("A5"))
                .sunk(false)
                .build();
        Ship sunkEnemyShip = Ship.builder()
                .type("Submarine")
                .size(2)
                .cells(List.of("B1", "B2"))
                .hits(List.of("B1", "B2"))
                .sunk(true)
                .build();
        Board cpuBoard = Board.builder()
                .ships(List.of(floatingEnemyShip, sunkEnemyShip))
                .shotsReceived(List.of("A5", "B1", "B2"))
                .build();

        Game updatedGame = Game.builder()
                .id(gameId)
                .status(GameStatus.PLAYING)
                .cpuBoard(cpuBoard)
                .build();

        when(gameService.playerMove(eq(gameId), eq("A5"), eq(USERNAME))).thenReturn(updatedGame);

        mockMvc.perform(post("/api/v1/games/{gameId}/fire", gameId)
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId))
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells").isEmpty())
                .andExpect(jsonPath("$.cpuBoard.ships[0].hits").isEmpty())
                .andExpect(jsonPath("$.cpuBoard.ships[1].cells[0]").value("B1"))
                .andExpect(jsonPath("$.cpuBoard.ships[1].cells[1]").value("B2"))
                .andExpect(jsonPath("$.cpuBoard.hits[0]").value("A5"));
    }

    @Test
    void cpuTurn_ShouldRevealEnemyShips_WhenGameIsFinished() throws Exception {
        String gameId = "game-abc-123";
        Ship enemyShip = Ship.builder()
                .type("Destroyer")
                .size(2)
                .cells(List.of("A5", "A6"))
                .hits(List.of())
                .sunk(false)
                .build();
        Game finishedGame = Game.builder()
                .id(gameId)
                .status(GameStatus.FINISHED)
                .cpuBoard(Board.builder().ships(List.of(enemyShip)).build())
                .build();

        when(gameService.playCpuTurn(eq(gameId), eq(USERNAME))).thenReturn(finishedGame);

        mockMvc.perform(post("/api/v1/games/{gameId}/cpu-turn", gameId)
                        .principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells[0]").value("A5"))
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells[1]").value("A6"));
    }

    @Test
    void fire_ShouldReturnBadRequest_WhenCoordinateIsMissing() throws Exception {
        FireRequest request = new FireRequest(null);

        mockMvc.perform(post("/api/v1/games/game-abc-123/fire")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cpuTurn_ShouldReturnUpdatedGame() throws Exception {
        String gameId = "game-abc-123";
        Game gameAfterCpu = new Game();
        gameAfterCpu.setId(gameId);

        when(gameService.playCpuTurn(eq(gameId), eq(USERNAME))).thenReturn(gameAfterCpu);

        mockMvc.perform(post("/api/v1/games/{gameId}/cpu-turn", gameId)
                        .principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId));
    }
}
