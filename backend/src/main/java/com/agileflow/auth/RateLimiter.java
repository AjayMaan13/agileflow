package com.agileflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/** Allows a fixed number of attempts per key in each time window. */
public class RateLimiter {

    private static final int PURGE_ABOVE = 10_000;

    private record Window(long startMillis, int attempts) {
    }

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /**
     * Counts one attempt for the key.
     *
     * @return 0 if it is allowed, otherwise the seconds to wait before trying again
     */
    public long tryAcquire(String key) {
        long now = clock.millis();
        if (windows.size() > PURGE_ABOVE) {
            windows.values().removeIf(window -> now - window.startMillis() >= windowMillis);
        }
        long[] secondsToWait = {0};
        windows.compute(key, (k, window) -> {
            if (window == null || now - window.startMillis() >= windowMillis) {
                return new Window(now, 1);
            }
            if (window.attempts() >= limit) {
                secondsToWait[0] = Math.max(1, (window.startMillis() + windowMillis - now + 999) / 1000);
                return window;
            }
            return new Window(window.startMillis(), window.attempts() + 1);
        });
        return secondsToWait[0];
    }
}
