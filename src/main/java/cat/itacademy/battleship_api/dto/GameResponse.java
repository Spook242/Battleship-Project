package cat.itacademy.battleship_api.dto;

import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.enums.GameStatus;
import cat.itacademy.battleship_api.model.enums.PlayerTurn;

public record GameResponse(
        String id,
        Long playerId,
        GameStatus status,
        PlayerTurn turn,
        PlayerTurn winner,
        BoardResponse playerBoard,
        BoardResponse cpuBoard
) {
    public static GameResponse from(Game game) {
        boolean revealEnemyBoard = game.getStatus() == GameStatus.FINISHED;
        return new GameResponse(
                game.getId(),
                game.getPlayerId(),
                game.getStatus(),
                game.getTurn(),
                game.getWinner(),
                BoardResponse.from(game.getPlayerBoard(), true),
                BoardResponse.from(game.getCpuBoard(), revealEnemyBoard)
        );
    }
}
