package cat.itacademy.battleship_api.repository;

import cat.itacademy.battleship_api.model.Match;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MatchRepository extends MongoRepository<Match, String> {

    Optional<Match> findByRoomCode(String roomCode);

    boolean existsByRoomCode(String roomCode);
}
