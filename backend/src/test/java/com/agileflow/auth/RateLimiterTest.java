package com.agileflow.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    /** A clock the test can move. */
    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-11T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final TestClock clock = new TestClock();
    private final RateLimiter limiter = new RateLimiter(3, Duration.ofMinutes(1), clock);

    @Test
    void allowsUpToTheLimitThenBlocks() {
        assertThat(limiter.tryAcquire("a")).isZero();
        assertThat(limiter.tryAcquire("a")).isZero();
        assertThat(limiter.tryAcquire("a")).isZero();

        assertThat(limiter.tryAcquire("a")).isPositive();
    }

    @Test
    void saysHowLongToWait() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("a");
        }
        clock.advance(Duration.ofSeconds(45));

        assertThat(limiter.tryAcquire("a")).isEqualTo(15);
    }

    @Test
    void keepsBlockedAttemptsFromExtendingTheWait() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("a");
        }
        clock.advance(Duration.ofSeconds(30));
        limiter.tryAcquire("a");
        clock.advance(Duration.ofSeconds(30));

        assertThat(limiter.tryAcquire("a")).isZero();
    }

    @Test
    void startsFreshAfterTheWindow() {
        for (int i = 0; i < 4; i++) {
            limiter.tryAcquire("a");
        }
        clock.advance(Duration.ofMinutes(1));

        assertThat(limiter.tryAcquire("a")).isZero();
    }

    @Test
    void countsEachKeySeparately() {
        for (int i = 0; i < 4; i++) {
            limiter.tryAcquire("a");
        }

        assertThat(limiter.tryAcquire("a")).isPositive();
        assertThat(limiter.tryAcquire("b")).isZero();
    }
}
