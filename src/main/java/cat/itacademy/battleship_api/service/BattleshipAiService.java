package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Coordinate;
import cat.itacademy.battleship_api.model.Ship;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class BattleshipAiService {

    private static final int MAX_HUNT_ATTEMPTS = 5000;
    private static final int[][] CARDINAL_DIRECTIONS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private final Random random = new Random();

    public String calculateCpuTarget(Board opponentBoard) {
        Set<String> shotsFired = opponentBoard.getShotsReceived() == null
                ? Set.of()
                : new HashSet<>(opponentBoard.getShotsReceived());

        List<Ship> damagedShips = opponentBoard.getShips().stream()
                .filter(ship -> !ship.isSunk() && ship.getHits() != null && !ship.getHits().isEmpty())
                .toList();

        for (Ship ship : damagedShips) {
            if (ship.getHits().size() >= 2) {
                String lineTarget = getLineStrategyTarget(ship.getHits(), shotsFired);
                if (lineTarget != null) {
                    return lineTarget;
                }
            }
        }

        for (Ship ship : damagedShips) {
            for (String hit : ship.getHits()) {
                for (Coordinate neighbor : getNeighbors(Coordinate.parse(hit))) {
                    String notation = neighbor.toNotation();
                    if (!shotsFired.contains(notation)) {
                        return notation;
                    }
                }
            }
        }

        int minShipSize = getSmallestAliveShipSize(opponentBoard);
        return generateSmartGapCoordinate(shotsFired, minShipSize);
    }

    private int getSmallestAliveShipSize(Board board) {
        return board.getShips().stream()
                .filter(ship -> !ship.isSunk())
                .mapToInt(Ship::getSize)
                .min()
                .orElse(2);
    }

    private String generateSmartGapCoordinate(Set<String> shots, int targetSize) {
        int attempts = 0;

        while (attempts < MAX_HUNT_ATTEMPTS) {
            Coordinate candidate = new Coordinate(
                    random.nextInt(Coordinate.BOARD_SIZE),
                    random.nextInt(Coordinate.BOARD_SIZE));
            String notation = candidate.toNotation();
            attempts++;

            if (!shots.contains(notation) && fitsInGap(candidate, shots, targetSize)) {
                return notation;
            }
        }

        return findFirstFreeCell(shots);
    }

    private boolean fitsInGap(Coordinate origin, Set<String> shots, int targetSize) {
        int freeHorizontal = countFreeSpaces(origin, 0, -1, shots) + 1 + countFreeSpaces(origin, 0, 1, shots);
        if (freeHorizontal >= targetSize) {
            return true;
        }

        int freeVertical = countFreeSpaces(origin, -1, 0, shots) + 1 + countFreeSpaces(origin, 1, 0, shots);
        return freeVertical >= targetSize;
    }

    private int countFreeSpaces(Coordinate origin, int dRow, int dCol, Set<String> shots) {
        int count = 0;
        Optional<Coordinate> next = origin.offset(dRow, dCol);

        while (next.isPresent() && !shots.contains(next.get().toNotation())) {
            count++;
            next = next.get().offset(dRow, dCol);
        }
        return count;
    }

    private String getLineStrategyTarget(List<String> hits, Set<String> alreadyShot) {
        List<Coordinate> parsed = hits.stream().map(Coordinate::parse).toList();
        int minRow = parsed.stream().mapToInt(Coordinate::row).min().orElseThrow();
        int maxRow = parsed.stream().mapToInt(Coordinate::row).max().orElseThrow();
        int minCol = parsed.stream().mapToInt(Coordinate::col).min().orElseThrow();
        int maxCol = parsed.stream().mapToInt(Coordinate::col).max().orElseThrow();

        if (minRow == maxRow) {
            Optional<String> left = new Coordinate(minRow, minCol).offset(0, -1)
                    .map(Coordinate::toNotation)
                    .filter(c -> !alreadyShot.contains(c));
            if (left.isPresent()) {
                return left.get();
            }
            return new Coordinate(minRow, maxCol).offset(0, 1)
                    .map(Coordinate::toNotation)
                    .filter(c -> !alreadyShot.contains(c))
                    .orElse(null);
        }

        if (minCol == maxCol) {
            Optional<String> up = new Coordinate(minRow, minCol).offset(-1, 0)
                    .map(Coordinate::toNotation)
                    .filter(c -> !alreadyShot.contains(c));
            if (up.isPresent()) {
                return up.get();
            }
            return new Coordinate(maxRow, minCol).offset(1, 0)
                    .map(Coordinate::toNotation)
                    .filter(c -> !alreadyShot.contains(c))
                    .orElse(null);
        }

        return null;
    }

    private List<Coordinate> getNeighbors(Coordinate origin) {
        List<Coordinate> neighbors = new ArrayList<>(CARDINAL_DIRECTIONS.length);
        for (int[] dir : CARDINAL_DIRECTIONS) {
            origin.offset(dir[0], dir[1]).ifPresent(neighbors::add);
        }
        Collections.shuffle(neighbors, random);
        return neighbors;
    }

    private String findFirstFreeCell(Set<String> shots) {
        for (int row = 0; row < Coordinate.BOARD_SIZE; row++) {
            for (int col = 0; col < Coordinate.BOARD_SIZE; col++) {
                String notation = new Coordinate(row, col).toNotation();
                if (!shots.contains(notation)) {
                    return notation;
                }
            }
        }
        throw new IllegalStateException("No available cells left on board");
    }
}
