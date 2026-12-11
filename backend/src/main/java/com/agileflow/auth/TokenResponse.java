package com.agileflow.auth;

import java.time.Instant;

public record TokenResponse(String token, Instant expiresAt, UserResponse user) {
}
