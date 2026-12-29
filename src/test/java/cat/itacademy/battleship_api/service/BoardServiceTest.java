package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Ship;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BoardServiceTest {

    private final BoardService boardService = new BoardService();

    private List<Ship> validFleet() {
        return List.of(
                Ship.builder().type("Carrier").size(5).cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                Ship.builder().type("Battleship").size(4).cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().type("Cruiser").size(3).cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().type("Submarine").size(3).cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().type("Destroyer").size(2).cells(List.of("J9", "J10")).build()
        );
    }

    @Test
    void validateAndNormalizeFleet_ShouldAcceptValidFleetAndResetTamperedFields() {
        List<Ship> tamperedFleet = List.of(
                Ship.builder().type("Carrier").size(999).cells(List.of("A1", "A2", "A3", "A4", "A5")).hits(List.of("A1")).sunk(true).build(),
                Ship.builder().type("Battleship").size(1).cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().type("Cruiser").size(3).cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().type("Submarine").size(3).cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().type("Destroyer").size(2).cells(List.of("J9", "J10")).build()
        );

        List<Ship> normalized = boardService.validateAndNormalizeFleet(tamperedFleet);

        assertEquals(5, normalized.size());
        assertEquals(5, normalized.get(0).getSize());
        assertTrue(normalized.get(0).getHits().isEmpty());
        assertFalse(normalized.get(0).isSunk());
        assertEquals(4, normalized.get(1).getSize());
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectWrongNumberOfShips() {
        List<Ship> fourShips = validFleet().subList(0, 4);
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(fourShips));
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(null));
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectWrongFleetSizes() {
        List<Ship> wrongSizes = List.of(
                Ship.builder().cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                Ship.builder().cells(List.of("B1", "B2", "B3", "B4", "B5")).build(),
                Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().cells(List.of("J9", "J10")).build()
        );
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(wrongSizes));
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectOverlappingShips() {
        List<Ship> overlapping = List.of(
                Ship.builder().cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                Ship.builder().cells(List.of("A1", "B1", "C1", "D1")).build(),
                Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().cells(List.of("J9", "J10")).build()
        );
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(overlapping));
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectDiagonalOrNonContiguousShips() {
        List<Ship> diagonal = List.of(
                Ship.builder().cells(List.of("A1", "B2", "C3", "D4", "E5")).build(),
                Ship.builder().cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().cells(List.of("J9", "J10")).build()
        );
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(diagonal));

        List<Ship> gap = List.of(
                Ship.builder().cells(List.of("A1", "A2", "A3", "A4", "A6")).build(),
                Ship.builder().cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().cells(List.of("J9", "J10")).build()
        );
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(gap));
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectInvalidCoordinates() {
        for (String badCoord : List.of("K1", "A11", "A0", "a1", "A01", "")) {
            List<Ship> invalid = List.of(
                    Ship.builder().cells(List.of("A1", "A2", "A3", "A4", "A5")).build(),
                    Ship.builder().cells(List.of("C1", "D1", "E1", "F1")).build(),
                    Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                    Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                    Ship.builder().cells(List.of("J9", badCoord)).build()
            );
            assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(invalid),
                    "Expected rejection for coordinate: " + badCoord);
        }
    }

    @Test
    void validateAndNormalizeFleet_ShouldRejectDuplicateCellWithinSameShip() {
        List<Ship> duplicated = List.of(
                Ship.builder().cells(List.of("A1", "A2", "A3", "A4", "A4")).build(),
                Ship.builder().cells(List.of("C1", "D1", "E1", "F1")).build(),
                Ship.builder().cells(List.of("H2", "H3", "H4")).build(),
                Ship.builder().cells(List.of("E6", "F6", "G6")).build(),
                Ship.builder().cells(List.of("J9", "J10")).build()
        );
        assertThrows(InvalidGameActionException.class, () -> boardService.validateAndNormalizeFleet(duplicated));
    }

    @Test
    void processShot_ShouldRejectInvalidCoordinateFormat() {
        Board board = new Board();
        assertThrows(InvalidMoveException.class, () -> boardService.processShot(board, "Z99"));
        assertThrows(InvalidMoveException.class, () -> boardService.processShot(board, null));
        assertThrows(InvalidMoveException.class, () -> boardService.processShot(board, "a1"));
    }

    @Test
    void shipReceiveHit_ShouldSinkBasedOnCellsSize() {
        Ship ship = Ship.builder()
                .size(99)
                .cells(new ArrayList<>(List.of("A1", "A2")))
                .hits(new ArrayList<>())
                .sunk(false)
                .build();

        assertTrue(ship.receiveHit("A1"));
        assertFalse(ship.isSunk());
        assertTrue(ship.receiveHit("A2"));
        assertTrue(ship.isSunk());
    }
}
