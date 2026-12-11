package com.agileflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

class SecurityConfigTest {

    private static final String SECRET = "a-secret-that-is-at-least-32-bytes-long";

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void refusesAConfiguredSecretThatIsTooShort() {
        assertThatThrownBy(() -> config.jwtKey(properties("too-short")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void usesTheConfiguredSecret() {
        SecretKey key = config.jwtKey(properties(SECRET));

        assertThat(key.getEncoded()).isEqualTo(SECRET.getBytes());
    }

    @Test
    void generatesADifferentRandomKeyWhenNoSecretIsSet() {
        SecretKey first = config.jwtKey(properties(""));
        SecretKey second = config.jwtKey(properties(null));

        assertThat(first.getEncoded()).hasSize(32).isNotEqualTo(second.getEncoded());
    }

    @Test
    void acceptsTokensItSignedItself() {
        SecretKey key = config.jwtKey(properties(SECRET));

        assertThat(config.jwtDecoder(key).decode(token(key, "agileflow", 3600)).getSubject()).isEqualTo("7");
    }

    @Test
    void rejectsTokensFromAnotherIssuer() {
        SecretKey key = config.jwtKey(properties(SECRET));

        assertThatThrownBy(() -> config.jwtDecoder(key).decode(token(key, "someone-else", 3600)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        SecretKey ours = config.jwtKey(properties(SECRET));
        SecretKey theirs = config.jwtKey(properties("a-different-secret-also-32-bytes-or-more"));
        JwtDecoder decoder = config.jwtDecoder(ours);

        assertThatThrownBy(() -> decoder.decode(token(theirs, "agileflow", 3600))).isInstanceOf(JwtException.class);
    }

    private String token(SecretKey key, String issuer, long validForSeconds) {
        JwtEncoder encoder = config.jwtEncoder(key);
        Instant now = Instant.now();
        return encoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        JwtClaimsSet.builder()
                                .issuer(issuer)
                                .subject("7")
                                .issuedAt(now)
                                .expiresAt(now.plusSeconds(validForSeconds))
                                .build()))
                .getTokenValue();
    }

    private static JwtProperties properties(String secret) {
        return new JwtProperties(secret, Duration.ofHours(1));
    }
}
