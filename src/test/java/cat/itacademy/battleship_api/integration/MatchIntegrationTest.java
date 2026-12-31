package cat.itacademy.battleship_api.integration;

import cat.itacademy.battleship_api.dto.AuthRequest;
import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.dto.JoinMatchRequest;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.repository.MatchRepository;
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
class MatchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        matchRepository.deleteAll();
        playerRepository.deleteAll();
    }

    private String registerAndGetToken(String username, String password) throws Exception {
        AuthRequest authRequest = new AuthRequest(username, password);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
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
    @DisplayName("Integración PvP: Crear -> Unirse -> Ready x2 -> Disparar -> Bloquear tercero -> Rendirse")
    void fullPvpMatchFlow() throws Exception {
        String aliceToken = registerAndGetToken("AlicePvP", "Secret123!");
        String bobToken = registerAndGetToken("BobPvP", "Secret123!");
        String intruderToken = registerAndGetToken("IntruderPvP", "Secret123!");

        MvcResult createResult = mockMvc.perform(post("/api/v1/matches")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING_FOR_OPPONENT"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String matchId = created.get("id").asText();
        String roomCode = created.get("roomCode").asText();

        mockMvc.perform(post("/api/v1/matches/join")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new JoinMatchRequest(roomCode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SETUP"))
                .andExpect(jsonPath("$.opponentUsername").value("AlicePvP"));

        String fleetJson = objectMapper.writeValueAsString(validFleet());

        mockMvc.perform(post("/api/v1/matches/" + matchId + "/ready")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fleetJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SETUP"))
                .andExpect(jsonPath("$.myReady").value(true));

        mockMvc.perform(post("/api/v1/matches/" + matchId + "/ready")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fleetJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.yourTurn").value(false));

        mockMvc.perform(post("/api/v1/matches/" + matchId + "/fire")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FireRequest("A1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opponentBoard.ships[0].cells").isEmpty());

        Match saved = matchRepository.findById(matchId).orElseThrow();
        assertTrue(saved.getPlayer2Board().getShotsReceived().contains("A1"));

        mockMvc.perform(get("/api/v1/matches/" + matchId)
                        .header("Authorization", "Bearer " + intruderToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/v1/matches/" + matchId + "/surrender")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"))
                .andExpect(jsonPath("$.finishReason").value("SURRENDER"))
                .andExpect(jsonPath("$.youWon").value(false));

        mockMvc.perform(get("/api/v1/matches/" + matchId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.youWon").value(true))
                .andExpect(jsonPath("$.opponentBoard.ships[0].cells").isNotEmpty());
    }
}
