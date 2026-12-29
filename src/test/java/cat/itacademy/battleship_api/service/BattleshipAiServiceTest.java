package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Ship;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BattleshipAiServiceTest {

    private final BattleshipAiService aiService = new BattleshipAiService();

    @Test
    void calculateCpuTarget_ShouldReturnValidCoordinateAndNeverRepeatShot() {
        List<String> shots = new ArrayList<>();
        for (char r = 'A'; r <= 'J'; r++) {
            for (int c = 1; c <= 10; c++) {
                if (!(r == 'J' && c == 10)) {
                    shots.add("" + r + c);
                }
            }
        }
        Board board = Board.builder()
                .ships(List.of(Ship.builder().size(2).cells(List.of("J9", "J10")).build()))
                .shotsReceived(shots)
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertEquals("J10", target);
    }

    @Test
    void calculateCpuTarget_ShouldTargetAdjacentCell_WhenSingleOpenHitExists() {
        Ship ship = Ship.builder()
                .size(3)
                .cells(List.of("E5", "E6", "E7"))
                .hits(new ArrayList<>(List.of("E5")))
                .sunk(false)
                .build();
        Board board = Board.builder()
                .ships(List.of(ship))
                .shotsReceived(new ArrayList<>(List.of("E5")))
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertTrue(Set.of("D5", "F5", "E4", "E6").contains(target),
                "Expected neighbor of E5, got: " + target);
    }

    @Test
    void calculateCpuTarget_ShouldFollowLine_WhenMultipleAlignedHitsExist() {
        Ship ship = Ship.builder()
                .size(4)
                .cells(List.of("C4", "C5", "C6", "C7"))
                .hits(new ArrayList<>(List.of("C4", "C5")))
                .sunk(false)
                .build();
        Board board = Board.builder()
                .ships(List.of(ship))
                .shotsReceived(new ArrayList<>(List.of("C4", "C5")))
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertTrue(Set.of("C3", "C6").contains(target),
                "Expected line continuation (C3 or C6), got: " + target);
    }

    @Test
    void calculateCpuTarget_ShouldReturnValidCoordinateOnEmptyBoard() {
        Board board = Board.builder()
                .ships(List.of(Ship.builder().size(5).cells(List.of("A1", "A2", "A3", "A4", "A5")).build()))
                .shotsReceived(new ArrayList<>())
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertNotNull(target);
        assertTrue(target.matches("^[A-J](10|[1-9])$"), "Invalid coordinate: " + target);
    }

    @Test
    void calculateCpuTarget_ShouldHandleColumn10Numerically() {
        Ship ship = Ship.builder()
                .size(3)
                .cells(List.of("A8", "A9", "A10"))
                .hits(new ArrayList<>(List.of("A9", "A10")))
                .sunk(false)
                .build();
        Board board = Board.builder()
                .ships(List.of(ship))
                .shotsReceived(new ArrayList<>(List.of("A9", "A10")))
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertEquals("A8", target);
    }

    @Test
    void calculateCpuTarget_ShouldNotMixHitsAcrossDifferentDamagedShips() {
        Ship shipA = Ship.builder()
                .size(3)
                .cells(List.of("A2", "A3", "A4"))
                .hits(new ArrayList<>(List.of("A2", "A3")))
                .sunk(false)
                .build();
        Ship shipB = Ship.builder()
                .size(2)
                .cells(List.of("F6", "G6"))
                .hits(new ArrayList<>(List.of("F6")))
                .sunk(false)
                .build();
        Board board = Board.builder()
                .ships(List.of(shipA, shipB))
                .shotsReceived(new ArrayList<>(List.of("A2", "A3", "F6")))
                .build();

        String target = aiService.calculateCpuTarget(board);

        assertTrue(Set.of("A1", "A4").contains(target),
                "Expected line target for shipA (A1 or A4), got: " + target);
    }

    @Test
    void calculateCpuTarget_ShouldThrow_WhenBoardIsCompletelyFull() {
        List<String> allShots = new ArrayList<>();
        for (char r = 'A'; r <= 'J'; r++) {
            for (int c = 1; c <= 10; c++) {
                allShots.add("" + r + c);
            }
        }
        Board board = Board.builder()
                .ships(List.of(Ship.builder().size(2).cells(List.of("A1", "A2")).build()))
                .shotsReceived(allShots)
                .build();

        assertThrows(IllegalStateException.class, () -> aiService.calculateCpuTarget(board));
    }
}
