package com.agileflow.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("agileflow.jwt")
public record JwtProperties(String secret, Duration expiresIn) {
}
