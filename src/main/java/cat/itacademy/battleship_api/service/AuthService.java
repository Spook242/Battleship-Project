package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.AuthRequest;
import cat.itacademy.battleship_api.dto.AuthResponse;
import cat.itacademy.battleship_api.exception.InvalidCredentialsException;
import cat.itacademy.battleship_api.exception.UsernameAlreadyExistsException;
import cat.itacademy.battleship_api.model.Player;
import cat.itacademy.battleship_api.repository.PlayerRepository;
import cat.itacademy.battleship_api.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid username or password";

    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse register(AuthRequest request) {
        if (playerRepository.findByUsername(request.username()).isPresent()) {
            throw new UsernameAlreadyExistsException("Username is already in use");
        }

        Player newPlayer = Player.builder()
                .username(request.username())
                .password(passwordEncoder.encode(request.password()))
                .build();

        playerRepository.save(newPlayer);

        String jwtToken = jwtService.generateToken(newPlayer.getUsername());
        return new AuthResponse(jwtToken, "User successfully registered");
    }

    public AuthResponse login(AuthRequest request) {
        Player player = playerRepository.findByUsername(request.username())
                .orElseThrow(() -> new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE));

        if (!passwordEncoder.matches(request.password(), player.getPassword())) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        String jwtToken = jwtService.generateToken(player.getUsername());
        return new AuthResponse(jwtToken, "Successful login");
    }
}
