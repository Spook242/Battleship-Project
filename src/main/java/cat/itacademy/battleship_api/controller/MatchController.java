package cat.itacademy.battleship_api.controller;

import cat.itacademy.battleship_api.dto.FireRequest;
import cat.itacademy.battleship_api.dto.JoinMatchRequest;
import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.service.MatchService;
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
@RequestMapping("/api/v1/matches")
@RequiredArgsConstructor
@Tag(name = "Match Controller", description = "Multiplayer 1v1 PvP match endpoints")
public class MatchController {

    private final MatchService matchService;

    @Operation(summary = "Create a PvP match room", description = "Creates a new room in WAITING_FOR_OPPONENT status with a unique 6-character code.")
    @PostMapping
    public ResponseEntity<MatchResponse> createMatch(Authentication authentication) {
        MatchResponse response = matchService.createMatch(authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Join a PvP match room", description = "Joins an existing room by its 6-character room code.")
    @PostMapping("/join")
    public ResponseEntity<MatchResponse> joinMatch(@Valid @RequestBody JoinMatchRequest request, Authentication authentication) {
        MatchResponse response = matchService.joinMatch(request.roomCode(), authentication.getName());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get match state", description = "Returns the match state masked from the authenticated participant's perspective.")
    @GetMapping("/{matchId}")
    public ResponseEntity<MatchResponse> getMatch(@PathVariable String matchId, Authentication authentication) {
        return ResponseEntity.ok(matchService.getMatch(matchId, authentication.getName()));
    }

    @Operation(summary = "Submit fleet and mark ready", description = "Validates the player's fleet and starts the match once both players are ready.")
    @PostMapping("/{matchId}/ready")
    public ResponseEntity<MatchResponse> ready(@PathVariable String matchId, @RequestBody List<Ship> ships, Authentication authentication) {
        return ResponseEntity.ok(matchService.placeFleetAndReady(matchId, ships, authentication.getName()));
    }

    @Operation(summary = "Fire at opponent", description = "Fires a shot on the opponent's board during the authenticated player's turn.")
    @PostMapping("/{matchId}/fire")
    public ResponseEntity<MatchResponse> fire(@PathVariable String matchId, @Valid @RequestBody FireRequest request, Authentication authentication) {
        return ResponseEntity.ok(matchService.fire(matchId, request.coordinate(), authentication.getName()));
    }

    @Operation(summary = "Surrender match", description = "Forfeits the match and awards victory to the opponent.")
    @PostMapping("/{matchId}/surrender")
    public ResponseEntity<MatchResponse> surrender(@PathVariable String matchId, Authentication authentication) {
        return ResponseEntity.ok(matchService.surrender(matchId, authentication.getName()));
    }
}
