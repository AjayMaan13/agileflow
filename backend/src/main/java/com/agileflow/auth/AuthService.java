package com.agileflow.auth;

import com.agileflow.common.ConflictException;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.UnauthorizedException;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    /** BCrypt only reads this many bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final String unknownUserHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            JwtProperties properties) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public TokenResponse register(RegisterRequest request) {
        if (tooLong(request.password())) {
            throw new InvalidRequestException("Password is too long");
        }
        if (users.existsByEmail(User.normalizeEmail(request.email()))) {
            throw emailTaken();
        }
        User user = new User(request.email(), request.name(), passwordEncoder.encode(request.password()));
        try {
            return issueToken(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            // Another request registered the same email between the check and the insert.
            throw emailTaken();
        }
    }

    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmail(User.normalizeEmail(request.email())).orElse(null);
        // Check a hash even for unknown emails, so response time does not reveal which exist.
        String hash = user == null ? unknownUserHash : user.getPasswordHash();
        if (tooLong(request.password()) || !passwordEncoder.matches(request.password(), hash) || user == null) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return issueToken(user);
    }

    public UserResponse me(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
    }

    private TokenResponse issueToken(User user) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(properties.expiresIn());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new TokenResponse(token, expiresAt, UserResponse.from(user));
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private static ConflictException emailTaken() {
        return new ConflictException("That email is already registered");
    }
}
