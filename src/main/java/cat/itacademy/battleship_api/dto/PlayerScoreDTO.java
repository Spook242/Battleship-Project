package cat.itacademy.battleship_api.dto;

public record PlayerScoreDTO(
        String username,
        long wins
) {}
