package cat.itacademy.battleship_api.repository;

import cat.itacademy.battleship_api.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerRepository extends JpaRepository<Player, Long> {

    Optional<Player> findByUsername(String username);

    List<Player> findTop10ByGamesWonGreaterThanOrderByGamesWonDesc(int minWins);

    List<Player> findTop10ByPvpGamesWonGreaterThanOrderByPvpGamesWonDesc(int minWins);
}