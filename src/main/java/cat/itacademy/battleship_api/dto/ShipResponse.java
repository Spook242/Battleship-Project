package cat.itacademy.battleship_api.dto;

import cat.itacademy.battleship_api.model.Ship;

import java.util.List;

public record ShipResponse(
        String type,
        int size,
        List<String> cells,
        List<String> hits,
        boolean sunk
) {
    public static ShipResponse from(Ship ship, boolean revealDetails) {
        boolean show = revealDetails || ship.isSunk();
        List<String> visibleCells = show && ship.getCells() != null ? List.copyOf(ship.getCells()) : List.of();
        List<String> visibleHits = show && ship.getHits() != null ? List.copyOf(ship.getHits()) : List.of();
        return new ShipResponse(ship.getType(), ship.getSize(), visibleCells, visibleHits, ship.isSunk());
    }
}
