package cat.itacademy.battleship_api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class GameAccessDeniedException extends RuntimeException {
    public GameAccessDeniedException(String message) {
        super(message);
    }
}
