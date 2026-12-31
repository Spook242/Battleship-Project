package cat.itacademy.battleship_api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class MatchConflictException extends RuntimeException {
    public MatchConflictException(String message) {
        super(message);
    }
}
