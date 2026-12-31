package cat.itacademy.battleship_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record JoinMatchRequest(
        @NotBlank(message = "Room code is required")
        @Pattern(regexp = "^[A-Z2-9]{6}$", message = "Invalid room code format")
        String roomCode
) {}
