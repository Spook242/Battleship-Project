package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Ship;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class BoardService {

    public static final List<Integer> FLEET_SIZES = List.of(5, 4, 3, 3, 2);
    private static final List<Integer> EXPECTED_SORTED_SIZES = FLEET_SIZES.stream().sorted().toList();
    private static final int MAX_PLACEMENT_ATTEMPTS = 1000;
    private static final Pattern COORDINATE_PATTERN = Pattern.compile("^[A-J](10|[1-9])$");

    private final Random random = new Random();


    public boolean processShot(Board board, String coordinate) {
        if (coordinate == null || !COORDINATE_PATTERN.matcher(coordinate).matches()) {
            throw new InvalidMoveException("Invalid coordinate format: " + coordinate);
        }

        if (board.getShotsReceived().contains(coordinate)) {
            throw new InvalidMoveException("Coordinate already fired: " + coordinate);
        }


        board.receiveShot(coordinate);


        for (Ship ship : board.getShips()) {
            if (ship.receiveHit(coordinate)) {
                return true;
            }
        }

        return false;
    }


    public List<Ship> validateAndNormalizeFleet(List<Ship> playerShips) {
        if (playerShips == null || playerShips.size() != FLEET_SIZES.size()) {
            throw new InvalidGameActionException("You must place exactly 5 valid ships!");
        }

        Set<String> occupiedCells = new HashSet<>();
        List<Integer> actualSizes = new ArrayList<>();
        List<Ship> normalizedShips = new ArrayList<>();

        for (Ship ship : playerShips) {
            if (ship == null || ship.getCells() == null || ship.getCells().isEmpty()) {
                throw new InvalidGameActionException("Each ship must contain valid coordinates.");
            }

            List<String> cells = ship.getCells();
            List<Integer> rows = new ArrayList<>(cells.size());
            List<Integer> cols = new ArrayList<>(cells.size());

            for (String cell : cells) {
                if (cell == null || !COORDINATE_PATTERN.matcher(cell).matches()) {
                    throw new InvalidGameActionException("Invalid ship coordinate: " + cell);
                }
                if (!occupiedCells.add(cell)) {
                    throw new InvalidGameActionException("Duplicate or overlapping ship coordinate: " + cell);
                }
                rows.add(cell.charAt(0) - 'A');
                cols.add(Integer.parseInt(cell.substring(1)) - 1);
            }

            validateAlignmentAndContiguity(rows, cols);

            int size = cells.size();
            actualSizes.add(size);

            String type = (ship.getType() != null && !ship.getType().isBlank()) ? ship.getType() : "Ship-" + size;
            normalizedShips.add(Ship.builder()
                    .type(type)
                    .size(size)
                    .cells(new ArrayList<>(cells))
                    .hits(new ArrayList<>())
                    .sunk(false)
                    .build());
        }

        Collections.sort(actualSizes);
        if (!actualSizes.equals(EXPECTED_SORTED_SIZES)) {
            throw new InvalidGameActionException("Invalid fleet composition. Required ship sizes: " + EXPECTED_SORTED_SIZES);
        }

        return normalizedShips;
    }

    private void validateAlignmentAndContiguity(List<Integer> rows, List<Integer> cols) {
        boolean sameRow = rows.stream().distinct().count() == 1;
        boolean sameCol = cols.stream().distinct().count() == 1;

        if (!sameRow && !sameCol) {
            throw new InvalidGameActionException("Ship coordinates must be aligned horizontally or vertically.");
        }

        List<Integer> axis = new ArrayList<>(sameRow ? cols : rows);
        Collections.sort(axis);
        for (int i = 1; i < axis.size(); i++) {
            if (axis.get(i) != axis.get(i - 1) + 1) {
                throw new InvalidGameActionException("Ship coordinates must be contiguous.");
            }
        }
    }

    public void placeShipsRandomly(Board board) {
        board.getShips().clear();
        board.getShotsReceived().clear();

        for (int size : FLEET_SIZES) {
            boolean placed = false;
            int attempts = 0;
            while (!placed) {
                if (attempts++ >= MAX_PLACEMENT_ATTEMPTS) {
                    throw new IllegalStateException("Failed to place ship of size " + size + " after " + MAX_PLACEMENT_ATTEMPTS + " attempts");
                }
                placed = tryToPlaceShip(board, size);
            }
        }
    }


    private boolean tryToPlaceShip(Board board, int size) {
        boolean horizontal = random.nextBoolean();
        int startRow = random.nextInt(10);
        int startCol = random.nextInt(10);

        List<String> shipCells = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            int currentRow = horizontal ? startRow : startRow + i;
            int currentCol = horizontal ? startCol + i : startCol;

            if (currentRow > 9 || currentCol > 9) return false;

            String coordinate = toCoordinate(currentRow, currentCol);

            if (isOccupied(board, coordinate)) return false;

            shipCells.add(coordinate);
        }


        Ship newShip = Ship.builder().type("Ship-" + size).size(size).cells(shipCells).build();

        board.addShip(newShip);
        return true;
    }

    private boolean isOccupied(Board board, String coordinate) {

        return board.getShips().stream().anyMatch(ship -> ship.getCells().contains(coordinate));
    }

    private String toCoordinate(int row, int col) {
        char rowChar = (char) ('A' + row);
        return rowChar + String.valueOf(col + 1);
    }
}