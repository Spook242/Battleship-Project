package cat.itacademy.battleship_api.controller;

import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.dto.GameResponse;
import cat.itacademy.battleship_api.dto.PlayerScoreDTO;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.service.GameService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/games")
@RequiredArgsConstructor
@Tag(name = "Game Controller", description = "Main controller for Battleship game logic")
public class GameController {

    private final GameService gameService;


    @Operation(summary = "Start a new game", description = "Creates a new game for the authenticated user via JWT.")
    @PostMapping("/new")
    public ResponseEntity<GameResponse> createGame(Authentication authentication) {
        Game game = gameService.startNewGame(authentication.getName());
        return new ResponseEntity<>(GameResponse.from(game), HttpStatus.CREATED);
    }

    @Operation(summary = "Get a game", description = "Returns the current state of a game owned by the authenticated player.")
    @GetMapping("/{gameId}")
    public ResponseEntity<GameResponse> getGame(@PathVariable String gameId, Authentication authentication) {
        Game game = gameService.getGame(gameId, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Place ships and start battle", description = "Receives the list of ships placed by the game owner.")
    @PostMapping("/{gameId}/start-battle")
    public ResponseEntity<GameResponse> startBattle(@PathVariable String gameId, @RequestBody List<Ship> ships, Authentication authentication) {

        Game game = gameService.startBattle(gameId, ships, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Fire a shot", description = "The game owner sends a coordinate (e.g., 'A1') to attack.")
    @PostMapping("/{gameId}/fire")
    public ResponseEntity<GameResponse> playerFire(@PathVariable String gameId, @Valid @RequestBody FireRequest request, Authentication authentication) {

        Game game = gameService.playerMove(gameId, request.coordinate(), authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "CPU turn", description = "Requests the AI to make its move in a game owned by the authenticated player.")
    @PostMapping("/{gameId}/cpu-turn")
    public ResponseEntity<GameResponse> cpuTurn(@PathVariable String gameId, Authentication authentication) {
        Game game = gameService.playCpuTurn(gameId, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Get ranking", description = "Returns the top 10 players ordered by wins.")
    @GetMapping("/ranking")
    public ResponseEntity<List<PlayerScoreDTO>> getHallOfFame() {
        return ResponseEntity.ok(gameService.getRanking());
    }
}