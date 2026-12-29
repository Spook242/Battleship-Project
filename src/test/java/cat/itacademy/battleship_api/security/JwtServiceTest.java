package cat.itacademy.battleship_api.security;

import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWRvLW5vdC11c2UtaW4tcHJvZHVjdGlvbg==";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 86400000L);
        jwtService.init();
    }

    @Test
    void generateToken_ShouldCreateValidToken_WithUsername() {
        String username = "ComandanteShepard";

        String token = jwtService.generateToken(username);

        assertNotNull(token, "El token no debe ser nulo");
        assertFalse(token.isEmpty(), "El token no debe estar vacío");
        assertEquals(username, jwtService.extractUsername(token));
    }

    @Test
    void generateToken_ShouldIncludeExtraClaims() {
        String username = "Player1";
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("gameId", "Partida-999");
        extraClaims.put("role", "ADMIN");

        String token = jwtService.generateToken(extraClaims, username);

        assertTrue(jwtService.isTokenValid(token, username));
        String gameId = jwtService.extractClaim(token, claims -> claims.get("gameId", String.class));
        assertEquals("Partida-999", gameId);
    }

    @Test
    void isTokenValid_ShouldReturnTrue_WhenUserMatches() {
        String username = "CapitanHaddock";
        String token = jwtService.generateToken(username);

        assertTrue(jwtService.isTokenValid(token, username));
    }

    @Test
    void isTokenValid_ShouldReturnFalse_WhenUserDoesNotMatch() {
        String token = jwtService.generateToken("Batman");

        assertFalse(jwtService.isTokenValid(token, "Joker"));
    }

    @Test
    void extractUsername_ShouldThrowExpiredJwtException_WhenTokenIsExpired() {
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", -1000L);
        String expiredToken = jwtService.generateToken("ExpiredUser");

        assertThrows(ExpiredJwtException.class, () -> jwtService.extractUsername(expiredToken));
    }

    @Test
    void extractValidUsername_ShouldReturnUsername_WhenTokenIsValid() {
        String token = jwtService.generateToken("Admiral");

        assertTrue(jwtService.extractValidUsername(token).isPresent());
        assertEquals("Admiral", jwtService.extractValidUsername(token).get());
    }
}
