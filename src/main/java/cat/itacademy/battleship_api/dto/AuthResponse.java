package cat.itacademy.battleship_api.dto;

public record AuthResponse(
        String token,
        String message
) {}
