package com.agileflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.common.ConflictException;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.UnauthorizedException;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    // A real encoder at the lowest cost: hashing is the behaviour under test.
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserRepository users;
    @Mock
    private JwtEncoder jwtEncoder;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, jwtEncoder,
                new JwtProperties("unused", Duration.ofHours(1)));
    }

    @Test
    void registerStoresANormalisedEmailAndAHashedPassword() {
        givenTokensAreIssued();
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        when(users.saveAndFlush(saved.capture())).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        service.register(new RegisterRequest("  Ada@Example.COM ", "Ada", "test-password-1"));

        assertThat(saved.getValue().getEmail()).isEqualTo("ada@example.com");
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("test-password-1");
        assertThat(passwordEncoder.matches("test-password-1", saved.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsATakenEmail() {
        when(users.existsByEmail("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("ada@example.com", "Ada", "test-password-1")))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerReportsALostRaceAsAConflict() {
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.register(new RegisterRequest("ada@example.com", "Ada", "test-password-1")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void registerRejectsAPasswordOverTheBcryptByteLimit() {
        String fortyTwoByteChars = "é".repeat(42);

        assertThatThrownBy(() -> service.register(new RegisterRequest("ada@example.com", "Ada", fortyTwoByteChars)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void loginReturnsATokenForTheRightPassword() {
        givenTokensAreIssued();
        when(users.findByEmail("ada@example.com")).thenReturn(Optional.of(existingUser()));

        TokenResponse response = service.login(new LoginRequest("ADA@example.com", "test-password-1"));

        assertThat(response.token()).isEqualTo("signed-token");
        assertThat(response.expiresAt()).isAfter(Instant.now());
    }

    @Test
    void loginRejectsAWrongPassword() {
        when(users.findByEmail("ada@example.com")).thenReturn(Optional.of(existingUser()));

        assertThatThrownBy(() -> service.login(new LoginRequest("ada@example.com", "wrong-password")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void loginGivesTheSameErrorForAnUnknownEmail() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", "test-password-1")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid email or password");
    }

    private void givenTokensAreIssued() {
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(
                new Jwt("signed-token", null, null, Map.of("alg", "HS256"), Map.of("sub", "1")));
    }

    private User existingUser() {
        return withId(new User("ada@example.com", "Ada", passwordEncoder.encode("test-password-1")));
    }

    private static User withId(User user) {
        ReflectionTestUtils.setField(user, "id", 1L);
        return user;
    }

    @Test
    void meReturnsTheSignedInUser() {
        when(users.findById(1L)).thenReturn(Optional.of(existingUser()));

        assertThat(service.me(1L).email()).isEqualTo("ada@example.com");
    }

    @Test
    void meFailsWhenTheUserWasDeleted() {
        when(users.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.me(1L)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void loginRejectsAPasswordOverTheBcryptByteLimit() {
        when(users.findByEmail("ada@example.com")).thenReturn(Optional.of(existingUser()));

        assertThatThrownBy(() -> service.login(new LoginRequest("ada@example.com", "é".repeat(42))))
                .isInstanceOf(UnauthorizedException.class);
    }
}
