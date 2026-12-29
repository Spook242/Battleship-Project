package cat.itacademy.battleship_api.model.enums;

import java.util.Arrays;
import java.util.List;

public enum ShipType {
    CARRIER(5),
    BATTLESHIP(4),
    CRUISER(3),
    SUBMARINE(3),
    DESTROYER(2);

    private static final List<Integer> EXPECTED_SORTED_SIZES = Arrays.stream(values())
            .map(ShipType::getSize)
            .sorted()
            .toList();

    private final int size;

    ShipType(int size) {
        this.size = size;
    }

    public int getSize() {
        return size;
    }

    public static List<Integer> expectedSortedSizes() {
        return EXPECTED_SORTED_SIZES;
    }
}
