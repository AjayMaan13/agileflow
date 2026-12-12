package com.agileflow.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** How many sign-in and registration attempts one client address may make per minute. */
@ConfigurationProperties("agileflow.rate-limit")
public record RateLimitProperties(int authAttemptsPerMinute) {
}
