package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.PlayerScoreDTO;
import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.exception.GameNotFoundException;
import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.exception.PlayerNotFoundException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Game;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.GameStatus;
import cat.itacademy.battleship_api.model.enums.PlayerTurn;
import cat.itacademy.battleship_api.repository.GameRepository;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final BattleshipAiService aiService;
    private final BoardService boardService;

    public Game startNewGame(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidGameActionException("Authenticated username is required");
        }

        Player player = findPlayerOrThrow(authenticatedUsername);

        Game game = Game.builder().playerId(player.getId()).status(GameStatus.SETUP).turn(PlayerTurn.PLAYER).playerBoard(new Board()).cpuBoard(new Board()).build();

        boardService.placeShipsRandomly(game.getCpuBoard());
        return gameRepository.save(game);
    }

    public Game getGame(String gameId, String authenticatedUsername) {
        return findOwnedGameOrThrow(gameId, authenticatedUsername);
    }

    public Game startBattle(String gameId, List<Ship> playerShips, String authenticatedUsername) {
        Game game = findOwnedGameOrThrow(gameId, authenticatedUsername);

        if (game.getStatus() != GameStatus.SETUP) {
            throw new InvalidGameActionException("Game is not in SETUP mode");
        }

        List<Ship> validatedShips = boardService.validateAndNormalizeFleet(playerShips);

        game.getPlayerBoard().setShips(validatedShips);
        game.setStatus(GameStatus.PLAYING);

        return gameRepository.save(game);
    }

    public Game playerMove(String gameId, String coordinate, String authenticatedUsername) {
        Game game = findOwnedGameOrThrow(gameId, authenticatedUsername);
        validateTurn(game, PlayerTurn.PLAYER);
        boolean hit = boardService.processShot(game.getCpuBoard(), coordinate);

        if (checkWinner(game)) {
            return gameRepository.save(game);
        }

        if (!hit) {
            game.setTurn(PlayerTurn.CPU);
        }

        return gameRepository.save(game);
    }

    public Game playCpuTurn(String gameId, String authenticatedUsername) {
        Game game = findOwnedGameOrThrow(gameId, authenticatedUsername);
        validateTurn(game, PlayerTurn.CPU);

        String target = aiService.calculateCpuTarget(game.getPlayerBoard());
        boolean hit = boardService.processShot(game.getPlayerBoard(), target);

        if (checkWinner(game)) {
            return gameRepository.save(game);
        }

        if (!hit) {
            game.setTurn(PlayerTurn.PLAYER);
        }
        return gameRepository.save(game);
    }

    private boolean checkWinner(Game game) {
        if (game.getCpuBoard().areAllShipsSunk()) {
            game.setWinner(PlayerTurn.PLAYER);
            game.setStatus(GameStatus.FINISHED);
            updatePlayerStats(game.getPlayerId(), true);
            return true;
        }

        if (game.getPlayerBoard().areAllShipsSunk()) {
            game.setWinner(PlayerTurn.CPU);
            game.setStatus(GameStatus.FINISHED);
            updatePlayerStats(game.getPlayerId(), false);
            return true;
        }
        return false;
    }

    private void updatePlayerStats(Long playerId, boolean won) {
        if (playerId == null) {
            return;
        }
        playerRepository.findById(playerId).ifPresent(player -> {
            if (won) {
                player.recordWin();
            } else {
                player.recordLoss();
            }
            playerRepository.save(player);
        });
    }

    public List<PlayerScoreDTO> getRanking() {
        return playerRepository.findTop10ByGamesWonGreaterThanOrderByGamesWonDesc(0).stream()
                .map(player -> new PlayerScoreDTO(player.getUsername(), player.getGamesWon()))
                .toList();
    }

    private Player findPlayerOrThrow(String username) {
        return playerRepository.findByUsername(username).orElseThrow(() -> new PlayerNotFoundException("Player not found: " + username));
    }

    private Game findGameOrThrow(String gameId) {
        return gameRepository.findById(gameId).orElseThrow(() -> new GameNotFoundException("Game not found with ID: " + gameId));
    }

    private Game findOwnedGameOrThrow(String gameId, String authenticatedUsername) {
        Player player = findPlayerOrThrow(authenticatedUsername);
        Game game = findGameOrThrow(gameId);

        if (!Objects.equals(game.getPlayerId(), player.getId())) {
            throw new GameAccessDeniedException("You do not have permission to access this game");
        }
        return game;
    }

    private void validateTurn(Game game, PlayerTurn expectedTurn) {
        if (game.getStatus() != GameStatus.PLAYING) {
            throw new InvalidGameActionException("Game is finished or not started.");
        }
        if (game.getTurn() != expectedTurn) {
            throw new InvalidMoveException("It is not " + expectedTurn + "'s turn.");
        }
    }
}