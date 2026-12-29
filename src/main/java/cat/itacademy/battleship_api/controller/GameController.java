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
@Tag(name = "Game Controller", description = "Controlador principal para la lógica del juego Battleship")
public class GameController {

    private final GameService gameService;


    @Operation(summary = "Inicia una nueva partida", description = "Crea una nueva partida para el usuario autenticado mediante JWT.")
    @PostMapping("/new")
    public ResponseEntity<GameResponse> createGame(Authentication authentication) {
        Game game = gameService.startNewGame(authentication.getName());
        return new ResponseEntity<>(GameResponse.from(game), HttpStatus.CREATED);
    }

    @Operation(summary = "Obtener una partida", description = "Devuelve el estado actual de una partida perteneciente al jugador autenticado.")
    @GetMapping("/{gameId}")
    public ResponseEntity<GameResponse> getGame(@PathVariable String gameId, Authentication authentication) {
        Game game = gameService.getGame(gameId, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Coloca los barcos e inicia la batalla", description = "Recibe la lista de barcos posicionados por el jugador propietario de la partida.")
    @PostMapping("/{gameId}/start-battle")
    public ResponseEntity<GameResponse> startBattle(@PathVariable String gameId, @RequestBody List<Ship> ships, Authentication authentication) {

        Game game = gameService.startBattle(gameId, ships, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Realizar un disparo", description = "El jugador propietario de la partida envía una coordenada (ej: 'A1') para atacar.")
    @PostMapping("/{gameId}/fire")
    public ResponseEntity<GameResponse> playerFire(@PathVariable String gameId, @Valid @RequestBody FireRequest request, Authentication authentication) {

        Game game = gameService.playerMove(gameId, request.coordinate(), authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Turno de la CPU", description = "Solicita a la IA que realice su movimiento en una partida del jugador autenticado.")
    @PostMapping("/{gameId}/cpu-turn")
    public ResponseEntity<GameResponse> cpuTurn(@PathVariable String gameId, Authentication authentication) {
        Game game = gameService.playCpuTurn(gameId, authentication.getName());
        return ResponseEntity.ok(GameResponse.from(game));
    }


    @Operation(summary = "Obtener Ranking", description = "Devuelve la lista de mejores jugadores y sus victorias.")
    @GetMapping("/ranking")
    public ResponseEntity<List<PlayerScoreDTO>> getHallOfFame() {
        return ResponseEntity.ok(gameService.getRanking());
    }
}