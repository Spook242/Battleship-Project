package cat.itacademy.battleship_api.model;

import cat.itacademy.battleship_api.model.enums.ShipType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoordinateTest {

    @Test
    void parseAndToNotation_ShouldRoundTripValidCoordinates() {
        Coordinate topLeft = Coordinate.parse("A1");
        assertEquals(0, topLeft.row());
        assertEquals(0, topLeft.col());
        assertEquals("A1", topLeft.toNotation());

        Coordinate bottomRight = Coordinate.parse("J10");
        assertEquals(9, bottomRight.row());
        assertEquals(9, bottomRight.col());
        assertEquals("J10", bottomRight.toNotation());
    }

    @Test
    void parse_ShouldRejectInvalidFormats() {
        for (String bad : List.of("", "a1", "A0", "K1", "A11", "A01", "1A")) {
            assertThrows(IllegalArgumentException.class, () -> Coordinate.parse(bad),
                    "Expected rejection for: " + bad);
        }
        assertThrows(IllegalArgumentException.class, () -> Coordinate.parse(null));
    }

    @Test
    void offset_ShouldReturnEmptyWhenOutOfBounds() {
        Coordinate origin = Coordinate.parse("A1");
        assertTrue(origin.offset(-1, 0).isEmpty());
        assertTrue(origin.offset(0, -1).isEmpty());
        assertEquals("B1", origin.offset(1, 0).orElseThrow().toNotation());
        assertEquals("A2", origin.offset(0, 1).orElseThrow().toNotation());
    }

    @Test
    void constructor_ShouldRejectOutOfBoundsIndices() {
        assertThrows(IllegalArgumentException.class, () -> new Coordinate(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Coordinate(10, 0));
        assertThrows(IllegalArgumentException.class, () -> new Coordinate(0, 10));
    }

    @Test
    void shipType_ShouldExposeStandardFleetSizes() {
        assertEquals(5, ShipType.values().length);
        assertEquals(List.of(2, 3, 3, 4, 5), ShipType.expectedSortedSizes());
    }
}
