package cat.itacademy.battleship_api.exception;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleNotFound_ShouldReturn404WithErrorResponse() {
        ResponseEntity<ErrorResponse> gameRes = handler.handleNotFound(new GameNotFoundException("Game not found"));
        assertEquals(HttpStatus.NOT_FOUND, gameRes.getStatusCode());
        assertNotNull(gameRes.getBody());
        assertEquals(404, gameRes.getBody().status());
        assertEquals("Game not found", gameRes.getBody().message());

        ResponseEntity<ErrorResponse> playerRes = handler.handleNotFound(new PlayerNotFoundException("Player not found"));
        assertEquals(HttpStatus.NOT_FOUND, playerRes.getStatusCode());
        assertEquals(404, playerRes.getBody().status());
    }

    @Test
    void handleNoResourceFound_ShouldReturn404() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "js/missing.js");
        ResponseEntity<ErrorResponse> res = handler.handleNoResourceFound(ex);

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(404, res.getBody().status());
        assertTrue(res.getBody().message().contains("js/missing.js"));
    }

    @Test
    void handleAccessDenied_ShouldReturn403() {
        ResponseEntity<ErrorResponse> res = handler.handleAccessDenied(
                new GameAccessDeniedException("Forbidden game"));

        assertEquals(HttpStatus.FORBIDDEN, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(403, res.getBody().status());
        assertEquals("Forbidden game", res.getBody().message());
    }

    @Test
    void handleBadRequest_ShouldReturn400() {
        ResponseEntity<ErrorResponse> moveRes = handler.handleBadRequest(new InvalidMoveException("Bad move"));
        assertEquals(HttpStatus.BAD_REQUEST, moveRes.getStatusCode());
        assertEquals(400, moveRes.getBody().status());

        ResponseEntity<ErrorResponse> actionRes = handler.handleBadRequest(
                new InvalidGameActionException("Bad action"));
        assertEquals(HttpStatus.BAD_REQUEST, actionRes.getStatusCode());
        assertEquals(400, actionRes.getBody().status());
    }

    @Test
    void handleValidation_ShouldReturn400WithFieldDetails() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "fireRequest");
        bindingResult.addError(new FieldError("fireRequest", "coordinate", "Coordinate is required"));

        Method dummyMethod = GlobalExceptionHandlerTest.class.getDeclaredMethod("handleValidation_ShouldReturn400WithFieldDetails");
        MethodParameter parameter = new MethodParameter(dummyMethod, -1);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ErrorResponse> res = handler.handleValidation(ex);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(400, res.getBody().status());
        assertEquals("coordinate: Coordinate is required", res.getBody().message());
    }

    @Test
    void handleUnreadableMessage_ShouldReturn400() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException("Invalid JSON", null, null);
        ResponseEntity<ErrorResponse> res = handler.handleUnreadableMessage(ex);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(400, res.getBody().status());
        assertEquals("Malformed JSON request body", res.getBody().message());
    }

    @Test
    void handleAllExceptions_ShouldReturn500WithoutLeakingInternalDetails() {
        ResponseEntity<ErrorResponse> res = handler.handleAllExceptions(
                new RuntimeException("Sensitive SQL error with table secret_users"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(500, res.getBody().status());
        assertEquals("Internal Server Error", res.getBody().message());
        assertFalse(res.getBody().message().contains("secret_users"));
    }

    @Test
    void handleInvalidCredentials_ShouldReturn401() {
        ResponseEntity<ErrorResponse> res = handler.handleInvalidCredentials(
                new InvalidCredentialsException("Invalid username or password"));

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(401, res.getBody().status());
    }

    @Test
    void handleUsernameConflict_ShouldReturn409() {
        ResponseEntity<ErrorResponse> res = handler.handleUsernameConflict(
                new UsernameAlreadyExistsException("Username is already in use"));

        assertEquals(HttpStatus.CONFLICT, res.getStatusCode());
        assertNotNull(res.getBody());
        assertEquals(409, res.getBody().status());
    }
}
