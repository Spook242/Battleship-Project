package cat.itacademy.battleship_api.dto;

import jakarta.validation.constraints.NotBlank;

public record EmoteRequest(@NotBlank(message = "Emote is required") String emote) {
}
