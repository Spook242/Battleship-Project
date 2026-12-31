package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.dto.PlayerScoreDTO;
import cat.itacademy.battleship_api.exception.GameAccessDeniedException;
import cat.itacademy.battleship_api.exception.GameNotFoundException;
import cat.itacademy.battleship_api.exception.InvalidGameActionException;
import cat.itacademy.battleship_api.exception.InvalidMoveException;
import cat.itacademy.battleship_api.exception.MatchConflictException;
import cat.itacademy.battleship_api.exception.PlayerNotFoundException;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.FinishReason;
import cat.itacademy.battleship_api.model.enums.MatchStatus;
import cat.itacademy.battleship_api.repository.MatchRepository;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchService {

    private static final String ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int ROOM_CODE_LENGTH = 6;
    private static final int MAX_CODE_ATTEMPTS = 10;
    private static final Duration WAITING_TTL = Duration.ofMinutes(30);
    private static final Duration SETUP_TTL = Duration.ofMinutes(60);
    private static final Set<String> ALLOWED_EMOTES = Set.of("SALUTE", "NICE_SHOT", "OOPS", "GOOD_LUCK", "FIRE", "GG");

    private final SecureRandom random = new SecureRandom();

    private final MatchRepository matchRepository;
    private final PlayerRepository playerRepository;
    private final BoardService boardService;
    private final MatchEventPublisher eventPublisher;

    public MatchResponse createMatch(String username) {
        Player player = findPlayerOrThrow(username);
        Instant now = Instant.now();

        Match match = Match.builder()
                .roomCode(generateUniqueRoomCode())
                .status(MatchStatus.WAITING_FOR_OPPONENT)
                .player1Id(player.getId())
                .player1Username(player.getUsername())
                .player1Board(new Board())
                .player2Board(new Board())
                .createdAt(now)
                .updatedAt(now)
                .expiresAt(now.plus(WAITING_TTL))
                .build();

        Match saved = matchRepository.save(match);
        log.info("Created PvP match {} (room {}) by {}", saved.getId(), saved.getRoomCode(), player.getUsername());
        return MatchResponse.forPlayer(saved, player.getId());
    }

    public MatchResponse joinMatch(String roomCode, String username) {
        Player player = findPlayerOrThrow(username);
        String normalizedCode = roomCode.trim().toUpperCase();

        Match match = matchRepository.findByRoomCode(normalizedCode)
                .orElseThrow(() -> new GameNotFoundException("Match not found with room code: " + normalizedCode));

        if (match.getStatus() != MatchStatus.WAITING_FOR_OPPONENT) {
            throw new MatchConflictException("Match is no longer accepting players");
        }

        if (match.isPlayer1(player.getId())) {
            throw new InvalidGameActionException("You cannot join your own match");
        }

        Instant now = Instant.now();
        match.setPlayer2Id(player.getId());
        match.setPlayer2Username(player.getUsername());
        match.setStatus(MatchStatus.SETUP);
        match.setUpdatedAt(now);
        match.setExpiresAt(now.plus(SETUP_TTL));

        Match saved = matchRepository.save(match);
        log.info("Player {} joined PvP match {} (room {})", player.getUsername(), saved.getId(), saved.getRoomCode());
        eventPublisher.publishToPlayer(saved, saved.getPlayer1Id(), "OPPONENT_JOINED", player.getUsername());
        return MatchResponse.forPlayer(saved, player.getId());
    }

    public MatchResponse getMatch(String matchId, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findMatchOrThrow(matchId);
        return MatchResponse.forPlayer(match, player.getId());
    }

    public MatchResponse placeFleetAndReady(String matchId, List<Ship> ships, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findParticipantMatchOrThrow(matchId, player.getId());

        if (match.getStatus() != MatchStatus.SETUP) {
            throw new InvalidGameActionException("Match is not in SETUP mode");
        }

        boolean isP1 = match.isPlayer1(player.getId());
        if ((isP1 && match.isPlayer1Ready()) || (!isP1 && match.isPlayer2Ready())) {
            throw new MatchConflictException("Fleet already submitted");
        }

        List<Ship> validatedShips = boardService.validateAndNormalizeFleet(ships);
        if (isP1) {
            match.getPlayer1Board().setShips(validatedShips);
            match.setPlayer1Ready(true);
        } else {
            match.getPlayer2Board().setShips(validatedShips);
            match.setPlayer2Ready(true);
        }

        if (match.areBothPlayersReady()) {
            match.setStatus(MatchStatus.PLAYING);
            match.setCurrentTurnPlayerId(match.getPlayer1Id());
            match.setExpiresAt(null);
            log.info("PvP match {} started (room {})", match.getId(), match.getRoomCode());
        }

        match.setUpdatedAt(Instant.now());
        Match saved = matchRepository.save(match);
        if (saved.getStatus() == MatchStatus.PLAYING) {
            eventPublisher.publishToBoth(saved, "BATTLE_STARTED", player.getUsername());
        } else {
            eventPublisher.publishToPlayer(saved, saved.getOpponentId(player.getId()), "OPPONENT_READY", player.getUsername());
        }
        return MatchResponse.forPlayer(saved, player.getId());
    }

    public MatchResponse fire(String matchId, String coordinate, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findParticipantMatchOrThrow(matchId, player.getId());

        if (match.getStatus() != MatchStatus.PLAYING) {
            throw new InvalidGameActionException("Match is not in PLAYING mode");
        }

        if (!Objects.equals(match.getCurrentTurnPlayerId(), player.getId())) {
            throw new InvalidMoveException("It is not your turn");
        }

        Board opponentBoard = match.isPlayer1(player.getId()) ? match.getPlayer2Board() : match.getPlayer1Board();
        String normalizedCoordinate = coordinate.trim().toUpperCase();
        boolean hit = boardService.processShot(opponentBoard, coordinate);
        boolean sunk = hit && opponentBoard.getShips().stream()
                .anyMatch(ship -> ship.isSunk() && ship.getCells().contains(normalizedCoordinate));

        if (opponentBoard.areAllShipsSunk()) {
            match.setStatus(MatchStatus.FINISHED);
            match.setWinnerPlayerId(player.getId());
            match.setFinishReason(FinishReason.ALL_SHIPS_SUNK);
            match.setCurrentTurnPlayerId(null);
            log.info("PvP match {} finished: winner {} (ALL_SHIPS_SUNK)", match.getId(), player.getUsername());
        } else if (!hit) {
            match.setCurrentTurnPlayerId(match.getOpponentId(player.getId()));
        }

        match.setUpdatedAt(Instant.now());
        Match saved = matchRepository.save(match);
        if (saved.getStatus() == MatchStatus.FINISHED) {
            recordPvpResult(saved.getWinnerPlayerId(), saved.getOpponentId(saved.getWinnerPlayerId()));
        }
        String eventType = saved.getStatus() == MatchStatus.FINISHED ? "MATCH_FINISHED" : "SHOT_FIRED";
        eventPublisher.publishShot(saved, eventType, player.getUsername(), normalizedCoordinate, hit, sunk);
        return MatchResponse.forPlayer(saved, player.getId());
    }

    public MatchResponse surrender(String matchId, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findParticipantMatchOrThrow(matchId, player.getId());

        if (match.getStatus() != MatchStatus.SETUP && match.getStatus() != MatchStatus.PLAYING) {
            throw new InvalidGameActionException("Match cannot be surrendered in status: " + match.getStatus());
        }

        match.setStatus(MatchStatus.FINISHED);
        match.setWinnerPlayerId(match.getOpponentId(player.getId()));
        match.setFinishReason(FinishReason.SURRENDER);
        match.setCurrentTurnPlayerId(null);
        match.setExpiresAt(null);
        match.setUpdatedAt(Instant.now());

        Match saved = matchRepository.save(match);
        log.info("Player {} surrendered PvP match {}", player.getUsername(), saved.getId());
        recordPvpResult(saved.getWinnerPlayerId(), player.getId());
        eventPublisher.publishToPlayer(saved, saved.getOpponentId(player.getId()), "MATCH_FINISHED", player.getUsername());
        return MatchResponse.forPlayer(saved, player.getId());
    }

    public List<PlayerScoreDTO> getPvpRanking() {
        return playerRepository.findTop10ByPvpGamesWonGreaterThanOrderByPvpGamesWonDesc(0)
                .stream()
                .map(p -> new PlayerScoreDTO(p.getUsername(), p.getPvpGamesWon()))
                .toList();
    }

    public MatchResponse rematch(String matchId, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findParticipantMatchOrThrow(matchId, player.getId());

        if (match.getStatus() != MatchStatus.FINISHED) {
            throw new InvalidGameActionException("Rematch is only available for finished matches");
        }

        if (match.getRematchMatchId() != null) {
            Match existing = findMatchOrThrow(match.getRematchMatchId());
            return MatchResponse.forPlayer(existing, player.getId());
        }

        Instant now = Instant.now();
        Match newMatch = Match.builder()
                .roomCode(generateUniqueRoomCode())
                .status(MatchStatus.SETUP)
                .player1Id(match.getPlayer2Id())
                .player1Username(match.getPlayer2Username())
                .player2Id(match.getPlayer1Id())
                .player2Username(match.getPlayer1Username())
                .player1Board(new Board())
                .player2Board(new Board())
                .createdAt(now)
                .updatedAt(now)
                .expiresAt(now.plus(SETUP_TTL))
                .build();

        Match savedNew = matchRepository.save(newMatch);
        match.setRematchMatchId(savedNew.getId());
        match.setUpdatedAt(now);
        matchRepository.save(match);

        log.info("Created PvP rematch {} from match {} by {}", savedNew.getId(), match.getId(), player.getUsername());
        eventPublisher.publishRematch(match.getId(), savedNew, player.getUsername());
        return MatchResponse.forPlayer(savedNew, player.getId());
    }

    public void sendEmote(String matchId, String emote, String username) {
        Player player = findPlayerOrThrow(username);
        Match match = findParticipantMatchOrThrow(matchId, player.getId());
        String normalized = emote == null ? "" : emote.trim().toUpperCase();
        if (!ALLOWED_EMOTES.contains(normalized)) {
            throw new InvalidGameActionException("Unsupported emote: " + emote);
        }
        eventPublisher.publishEmote(match, player.getUsername(), normalized);
    }

    private void recordPvpResult(Long winnerId, Long loserId) {
        if (winnerId != null) {
            playerRepository.findById(winnerId).ifPresent(p -> {
                p.recordPvpWin();
                playerRepository.save(p);
            });
        }
        if (loserId != null) {
            playerRepository.findById(loserId).ifPresent(p -> {
                p.recordPvpLoss();
                playerRepository.save(p);
            });
        }
    }

    public Long verifyParticipantAndGetPlayerId(String matchId, String username) {
        Player player = findPlayerOrThrow(username);
        findParticipantMatchOrThrow(matchId, player.getId());
        return player.getId();
    }

    public MatchResponse getMatchForPlayerId(String matchId, Long playerId) {
        Match match = findMatchOrThrow(matchId);
        return MatchResponse.forPlayer(match, playerId);
    }

    private Player findPlayerOrThrow(String username) {
        return playerRepository.findByUsername(username)
                .orElseThrow(() -> new PlayerNotFoundException("Player not found: " + username));
    }

    private Match findMatchOrThrow(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new GameNotFoundException("Match not found with ID: " + matchId));
    }

    private Match findParticipantMatchOrThrow(String matchId, Long playerId) {
        Match match = findMatchOrThrow(matchId);
        if (!match.isParticipant(playerId)) {
            throw new GameAccessDeniedException("You are not a participant in this match");
        }
        return match;
    }

    private String generateUniqueRoomCode() {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            StringBuilder code = new StringBuilder(ROOM_CODE_LENGTH);
            for (int i = 0; i < ROOM_CODE_LENGTH; i++) {
                code.append(ROOM_CODE_ALPHABET.charAt(random.nextInt(ROOM_CODE_ALPHABET.length())));
            }
            String candidate = code.toString();
            if (!matchRepository.existsByRoomCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique room code");
    }
}
