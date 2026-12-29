package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.AuthRequest;
import cat.itacademy.battleship_api.dto.AuthResponse;
import cat.itacademy.battleship_api.exception.InvalidCredentialsException;
import cat.itacademy.battleship_api.exception.UsernameAlreadyExistsException;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import cat.itacademy.battleship_api.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private AuthRequest request(String username, String password) {
        AuthRequest req = new AuthRequest();
        req.setUsername(username);
        req.setPassword(password);
        return req;
    }

    @Test
    void register_ShouldSaveEncodedPlayerAndReturnToken() {
        AuthRequest req = request("Captain", "plainPass");
        when(playerRepository.findByUsername("Captain")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("plainPass")).thenReturn("hashedPass");
        when(jwtService.generateToken("Captain")).thenReturn("jwt-token");

        AuthResponse res = authService.register(req);

        assertEquals("jwt-token", res.getToken());
        verify(playerRepository).save(argThat(p ->
                "Captain".equals(p.getUsername()) && "hashedPass".equals(p.getPassword())));
    }

    @Test
    void register_ShouldThrowConflict_WhenUsernameAlreadyExists() {
        when(playerRepository.findByUsername("Captain"))
                .thenReturn(Optional.of(Player.builder().username("Captain").password("hash").build()));

        assertThrows(UsernameAlreadyExistsException.class, () -> authService.register(request("Captain", "plainPass")));
        verify(playerRepository, never()).save(any());
    }

    @Test
    void login_ShouldReturnToken_WhenCredentialsMatch() {
        Player player = Player.builder().username("Captain").password("hashedPass").build();
        when(playerRepository.findByUsername("Captain")).thenReturn(Optional.of(player));
        when(passwordEncoder.matches("plainPass", "hashedPass")).thenReturn(true);
        when(jwtService.generateToken("Captain")).thenReturn("jwt-token");

        AuthResponse res = authService.login(request("Captain", "plainPass"));

        assertEquals("jwt-token", res.getToken());
        assertEquals("Successful login", res.getMessage());
    }

    @Test
    void login_ShouldThrowGenericInvalidCredentials_WhenUserNotFoundOrWrongPassword() {
        when(playerRepository.findByUsername("Unknown")).thenReturn(Optional.empty());
        InvalidCredentialsException missingUser = assertThrows(InvalidCredentialsException.class,
                () -> authService.login(request("Unknown", "plainPass")));

        Player player = Player.builder().username("Captain").password("hashedPass").build();
        when(playerRepository.findByUsername("Captain")).thenReturn(Optional.of(player));
        when(passwordEncoder.matches("wrongPass", "hashedPass")).thenReturn(false);
        InvalidCredentialsException wrongPass = assertThrows(InvalidCredentialsException.class,
                () -> authService.login(request("Captain", "wrongPass")));

        assertEquals(missingUser.getMessage(), wrongPass.getMessage());
        verify(jwtService, never()).generateToken(any());
    }
}
