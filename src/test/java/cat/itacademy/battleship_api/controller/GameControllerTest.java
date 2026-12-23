package cat.itacademy.battleship_api.controller;

import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.model.Game;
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

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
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

        mockMvc.perform(post("/game/new")
                        .principal(AUTH))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("game-abc-123"))
                .andExpect(jsonPath("$.playerId").value(1));
    }

    @Test
    void fire_ShouldReturnUpdatedGame_WhenCoordinateIsValid() throws Exception {
        String gameId = "game-abc-123";
        FireRequest request = new FireRequest();
        request.setCoordinate("A5");

        Game updatedGame = new Game();
        updatedGame.setId(gameId);

        when(gameService.playerMove(eq(gameId), eq("A5"), eq(USERNAME))).thenReturn(updatedGame);

        mockMvc.perform(post("/game/{gameId}/fire", gameId)
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId));
    }

    @Test
    void fire_ShouldReturnBadRequest_WhenCoordinateIsMissing() throws Exception {
        FireRequest request = new FireRequest();

        mockMvc.perform(post("/game/game-abc-123/fire")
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

        mockMvc.perform(post("/game/{gameId}/cpu-turn", gameId)
                        .principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId));
    }
}
