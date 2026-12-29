package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Ship;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class BattleshipAiService {

    private static final int MAX_HUNT_ATTEMPTS = 5000;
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
                for (String neighbor : getNeighbors(hit)) {
                    if (!shotsFired.contains(neighbor)) {
                        return neighbor;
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
            char row = (char) ('A' + random.nextInt(10));
            int col = 1 + random.nextInt(10);
            String coord = formatCoord(row, col);
            attempts++;

            if (!shots.contains(coord) && fitsInGap(row, col, shots, targetSize)) {
                return coord;
            }
        }

        return findFirstFreeCell(shots);
    }

    private boolean fitsInGap(char row, int col, Set<String> shots, int targetSize) {
        int freeLeft = countFreeSpaces(row, col, 0, -1, shots);
        int freeRight = countFreeSpaces(row, col, 0, 1, shots);
        if ((freeLeft + 1 + freeRight) >= targetSize) {
            return true;
        }

        int freeUp = countFreeSpaces(row, col, -1, 0, shots);
        int freeDown = countFreeSpaces(row, col, 1, 0, shots);
        return (freeUp + 1 + freeDown) >= targetSize;
    }

    private int countFreeSpaces(char startRow, int startCol, int dRow, int dCol, Set<String> shots) {
        int count = 0;
        char currentRow = (char) (startRow + dRow);
        int currentCol = startCol + dCol;

        while (isValidCoordinate(currentRow, currentCol)) {
            if (shots.contains(formatCoord(currentRow, currentCol))) {
                break;
            }
            count++;
            currentRow = (char) (currentRow + dRow);
            currentCol += dCol;
        }
        return count;
    }

    private String getLineStrategyTarget(List<String> hits, Set<String> alreadyShot) {
        int minRow = Integer.MAX_VALUE;
        int maxRow = Integer.MIN_VALUE;
        int minCol = Integer.MAX_VALUE;
        int maxCol = Integer.MIN_VALUE;

        for (String hit : hits) {
            int row = hit.charAt(0);
            int col = parseCol(hit);
            minRow = Math.min(minRow, row);
            maxRow = Math.max(maxRow, row);
            minCol = Math.min(minCol, col);
            maxCol = Math.max(maxCol, col);
        }

        if (minRow == maxRow) {
            char row = (char) minRow;
            String left = formatCoord(row, minCol - 1);
            if (isValidCoordinate(row, minCol - 1) && !alreadyShot.contains(left)) {
                return left;
            }
            String right = formatCoord(row, maxCol + 1);
            if (isValidCoordinate(row, maxCol + 1) && !alreadyShot.contains(right)) {
                return right;
            }
        } else if (minCol == maxCol) {
            String up = formatCoord((char) (minRow - 1), minCol);
            if (isValidCoordinate((char) (minRow - 1), minCol) && !alreadyShot.contains(up)) {
                return up;
            }
            String down = formatCoord((char) (maxRow + 1), minCol);
            if (isValidCoordinate((char) (maxRow + 1), minCol) && !alreadyShot.contains(down)) {
                return down;
            }
        }
        return null;
    }

    private List<String> getNeighbors(String coord) {
        List<String> neighbors = new ArrayList<>();
        char row = coord.charAt(0);
        int col = parseCol(coord);

        if (row > 'A') neighbors.add(formatCoord((char) (row - 1), col));
        if (row < 'J') neighbors.add(formatCoord((char) (row + 1), col));
        if (col > 1) neighbors.add(formatCoord(row, col - 1));
        if (col < 10) neighbors.add(formatCoord(row, col + 1));

        Collections.shuffle(neighbors, random);
        return neighbors;
    }

    private boolean isValidCoordinate(char row, int col) {
        return row >= 'A' && row <= 'J' && col >= 1 && col <= 10;
    }

    private String findFirstFreeCell(Set<String> shots) {
        for (char r = 'A'; r <= 'J'; r++) {
            for (int c = 1; c <= 10; c++) {
                String coord = formatCoord(r, c);
                if (!shots.contains(coord)) {
                    return coord;
                }
            }
        }
        throw new IllegalStateException("No available cells left on board");
    }

    private int parseCol(String coord) {
        return Integer.parseInt(coord.substring(1));
    }

    private String formatCoord(char row, int col) {
        return "" + row + col;
    }
}
