package cat.itacademy.battleship_api.integration;

import cat.itacademy.battleship_api.dto.AuthRequest;
import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.repository.GameRepository;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GameIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        gameRepository.deleteAll();
        playerRepository.deleteAll();
    }

    private String registerAndGetToken(String username, String password) throws Exception {
        AuthRequest authRequest = new AuthRequest(username, password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").exists())
                .andReturn();

        JsonNode jsonNode = objectMapper.readTree(result.getResponse().getContentAsString());
        return jsonNode.get("token").asText();
    }

    private List<Ship> validFleet() {
        return List.of(
                Ship.builder().type("Carrier").size(5).cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                Ship.builder().type("Battleship").size(4).cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().type("Cruiser").size(3).cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().type("Submarine").size(3).cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().type("Destroyer").size(2).cells(List.of("J9", "J10")).build()
        );
    }

    @Test
    @DisplayName("Integración: Registrar -> Crear Partida -> Colocar Flota -> Disparar -> Bloquear IDOR")
    void fullGameFlow() throws Exception {
        String ownerToken = registerAndGetToken("CapitanTest", "Secret123!");

        MvcResult createResult = mockMvc.perform(post("/api/v1/games/new")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.status").value("SETUP"))
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells").isEmpty())
                .andReturn();

        String gameId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(post("/api/v1/games/" + gameId + "/start-battle")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validFleet())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYING"));

        mockMvc.perform(get("/api/v1/games/" + gameId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId))
                .andExpect(jsonPath("$.cpuBoard.ships[0].cells").isEmpty());

        FireRequest fireRequest = new FireRequest("A1");
        mockMvc.perform(post("/api/v1/games/" + gameId + "/fire")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fireRequest)))
                .andExpect(status().isOk());

        Game gameSaved = gameRepository.findById(gameId).orElseThrow();
        assertTrue(gameSaved.getCpuBoard().getShotsReceived().contains("A1"));

        String intruderToken = registerAndGetToken("Intruder", "OtherPass123!");
        mockMvc.perform(post("/api/v1/games/" + gameId + "/fire")
                        .header("Authorization", "Bearer " + intruderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FireRequest("B2"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
