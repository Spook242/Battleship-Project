package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Coordinate;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.ShipType;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

@Service
public class BoardService {

    private static final int MAX_PLACEMENT_ATTEMPTS = 1000;

    private final Random random = new Random();

    public boolean processShot(Board board, String coordinate) {
        Coordinate parsed;
        try {
            parsed = Coordinate.parse(coordinate);
        } catch (IllegalArgumentException exception) {
            throw new InvalidMoveException(exception.getMessage());
        }

        String notation = parsed.toNotation();
        if (board.getShotsReceived().contains(notation)) {
            throw new InvalidMoveException("Coordinate already fired: " + notation);
        }

        board.receiveShot(notation);

        for (Ship ship : board.getShips()) {
            if (ship.receiveHit(notation)) {
                return true;
            }
        }

        return false;
    }

    public List<Ship> validateAndNormalizeFleet(List<Ship> playerShips) {
        if (playerShips == null || playerShips.size() != ShipType.values().length) {
            throw new InvalidGameActionException("You must place exactly 5 valid ships!");
        }

        Set<Coordinate> occupiedCells = new HashSet<>();
        List<Integer> actualSizes = new ArrayList<>();
        List<Ship> normalizedShips = new ArrayList<>();

        for (Ship ship : playerShips) {
            if (ship == null || ship.getCells() == null || ship.getCells().isEmpty()) {
                throw new InvalidGameActionException("Each ship must contain valid coordinates.");
            }

            List<Coordinate> parsedCells = new ArrayList<>(ship.getCells().size());
            for (String cell : ship.getCells()) {
                Coordinate coord;
                try {
                    coord = Coordinate.parse(cell);
                } catch (IllegalArgumentException exception) {
                    throw new InvalidGameActionException("Invalid ship coordinate: " + cell);
                }
                if (!occupiedCells.add(coord)) {
                    throw new InvalidGameActionException("Duplicate or overlapping ship coordinate: " + cell);
                }
                parsedCells.add(coord);
            }

            validateAlignmentAndContiguity(parsedCells);

            int size = parsedCells.size();
            actualSizes.add(size);

            String type = (ship.getType() != null && !ship.getType().isBlank()) ? ship.getType() : "Ship-" + size;
            normalizedShips.add(Ship.builder()
                    .type(type)
                    .size(size)
                    .cells(new ArrayList<>(parsedCells.stream().map(Coordinate::toNotation).toList()))
                    .hits(new ArrayList<>())
                    .sunk(false)
                    .build());
        }

        Collections.sort(actualSizes);
        if (!actualSizes.equals(ShipType.expectedSortedSizes())) {
            throw new InvalidGameActionException(
                    "Invalid fleet composition. Required ship sizes: " + ShipType.expectedSortedSizes());
        }

        return normalizedShips;
    }

    private void validateAlignmentAndContiguity(List<Coordinate> coordinates) {
        boolean sameRow = coordinates.stream().map(Coordinate::row).distinct().count() == 1;
        boolean sameCol = coordinates.stream().map(Coordinate::col).distinct().count() == 1;

        if (!sameRow && !sameCol) {
            throw new InvalidGameActionException("Ship coordinates must be aligned horizontally or vertically.");
        }

        List<Integer> axis = new ArrayList<>(coordinates.stream()
                .map(sameRow ? Coordinate::col : Coordinate::row)
                .toList());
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

        for (ShipType shipType : ShipType.values()) {
            boolean placed = false;
            int attempts = 0;
            while (!placed) {
                if (attempts++ >= MAX_PLACEMENT_ATTEMPTS) {
                    throw new IllegalStateException(
                            "Failed to place " + shipType + " after " + MAX_PLACEMENT_ATTEMPTS + " attempts");
                }
                placed = tryToPlaceShip(board, shipType);
            }
        }
    }

    private boolean tryToPlaceShip(Board board, ShipType shipType) {
        boolean horizontal = random.nextBoolean();
        int startRow = random.nextInt(Coordinate.BOARD_SIZE);
        int startCol = random.nextInt(Coordinate.BOARD_SIZE);
        int size = shipType.getSize();

        List<String> shipCells = new ArrayList<>(size);

        for (int i = 0; i < size; i++) {
            int currentRow = horizontal ? startRow : startRow + i;
            int currentCol = horizontal ? startCol + i : startCol;

            if (!Coordinate.isInBounds(currentRow, currentCol)) {
                return false;
            }

            String notation = new Coordinate(currentRow, currentCol).toNotation();
            if (isOccupied(board, notation)) {
                return false;
            }

            shipCells.add(notation);
        }

        Ship newShip = Ship.builder()
                .type(shipType.name())
                .size(size)
                .cells(shipCells)
                .build();

        board.addShip(newShip);
        return true;
    }

    private boolean isOccupied(Board board, String coordinate) {
        return board.getShips().stream().anyMatch(ship -> ship.getCells().contains(coordinate));
    }
}
