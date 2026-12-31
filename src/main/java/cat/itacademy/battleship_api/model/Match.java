package cat.itacademy.battleship_api.model;

import cat.itacademy.battleship_api.model.enums.FinishReason;
import cat.itacademy.battleship_api.model.enums.MatchStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Objects;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "matches")
public class Match {

    @Id
    private String id;

    @Indexed(unique = true)
    private String roomCode;

    @Version
    private Long version;

    @Builder.Default
    private MatchStatus status = MatchStatus.WAITING_FOR_OPPONENT;

    private Long player1Id;
    private String player1Username;
    private boolean player1Ready;
    @Builder.Default
    private Board player1Board = new Board();

    private Long player2Id;
    private String player2Username;
    private boolean player2Ready;
    @Builder.Default
    private Board player2Board = new Board();

    private Long currentTurnPlayerId;
    private Long winnerPlayerId;
    private FinishReason finishReason;
    private String rematchMatchId;

    private Instant createdAt;
    private Instant updatedAt;

    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    public boolean isPlayer1(Long playerId) {
        return playerId != null && Objects.equals(this.player1Id, playerId);
    }

    public boolean isPlayer2(Long playerId) {
        return playerId != null && Objects.equals(this.player2Id, playerId);
    }

    public boolean isParticipant(Long playerId) {
        return isPlayer1(playerId) || isPlayer2(playerId);
    }

    public Long getOpponentId(Long playerId) {
        if (isPlayer1(playerId)) {
            return this.player2Id;
        }
        if (isPlayer2(playerId)) {
            return this.player1Id;
        }
        throw new IllegalArgumentException("Player is not a participant in this match");
    }

    public boolean areBothPlayersReady() {
        return this.player1Ready && this.player2Ready;
    }
}
