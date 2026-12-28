package cat.itacademy.battleship_api.dto;

import cat.itacademy.battleship_api.model.Board;

import java.util.List;

public record BoardResponse(
        List<ShipResponse> ships,
        List<String> shotsReceived,
        List<String> hits
) {
    public static BoardResponse from(Board board, boolean revealShipDetails) {
        if (board == null) {
            return new BoardResponse(List.of(), List.of(), List.of());
        }

        List<ShipResponse> shipResponses = board.getShips() == null
                ? List.of()
                : board.getShips().stream()
                .map(ship -> ShipResponse.from(ship, revealShipDetails))
                .toList();

        List<String> shots = board.getShotsReceived() == null
                ? List.of()
                : List.copyOf(board.getShotsReceived());

        List<String> allHits = board.getShips() == null
                ? List.of()
                : board.getShips().stream()
                .filter(ship -> ship.getHits() != null)
                .flatMap(ship -> ship.getHits().stream())
                .toList();

        return new BoardResponse(shipResponses, shots, allHits);
    }
}
