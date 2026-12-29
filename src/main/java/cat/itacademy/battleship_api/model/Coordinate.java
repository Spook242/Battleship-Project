package cat.itacademy.battleship_api.model;

import java.util.Optional;
import java.util.regex.Pattern;

public record Coordinate(int row, int col) {

    public static final int BOARD_SIZE = 10;
    public static final String NOTATION_REGEX = "^[A-J](10|[1-9])$";
    private static final Pattern NOTATION_PATTERN = Pattern.compile(NOTATION_REGEX);

    public Coordinate {
        if (!isInBounds(row, col)) {
            throw new IllegalArgumentException("Coordinate out of bounds: (" + row + ", " + col + ")");
        }
    }

    public static Coordinate parse(String notation) {
        if (notation == null || !NOTATION_PATTERN.matcher(notation).matches()) {
            throw new IllegalArgumentException("Invalid coordinate format: " + notation);
        }
        int row = notation.charAt(0) - 'A';
        int col = Integer.parseInt(notation.substring(1)) - 1;
        return new Coordinate(row, col);
    }

    public static boolean isInBounds(int row, int col) {
        return row >= 0 && row < BOARD_SIZE && col >= 0 && col < BOARD_SIZE;
    }

    public String toNotation() {
        return String.valueOf((char) ('A' + row)) + (col + 1);
    }

    public Optional<Coordinate> offset(int dRow, int dCol) {
        int nextRow = row + dRow;
        int nextCol = col + dCol;
        if (!isInBounds(nextRow, nextCol)) {
            return Optional.empty();
        }
        return Optional.of(new Coordinate(nextRow, nextCol));
    }
}
