package cat.itacademy.battleship_api.model;

import jakarta.persistence.*;
import lombok.*;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "players")
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;


    @Builder.Default
    @Column(nullable = false)
    private int gamesPlayed = 0;

    @Builder.Default
    @Column(nullable = false)
    private int gamesWon = 0;

    @Builder.Default
    @Column(name = "pvp_games_played", nullable = false)
    private int pvpGamesPlayed = 0;

    @Builder.Default
    @Column(name = "pvp_games_won", nullable = false)
    private int pvpGamesWon = 0;

    @Column(nullable = false)
    private String password;

    public void recordWin() {
        this.gamesPlayed++;
        this.gamesWon++;
    }

    public void recordLoss() {
        this.gamesPlayed++;
    }

    public void recordPvpWin() {
        this.pvpGamesPlayed++;
        this.pvpGamesWon++;
    }

    public void recordPvpLoss() {
        this.pvpGamesPlayed++;
    }
}