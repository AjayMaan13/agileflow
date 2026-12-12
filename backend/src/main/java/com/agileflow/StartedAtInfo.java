package com.agileflow;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

/**
 * Publishes when this process started, at /actuator/info. A deploy always starts a new
 * process, even when the image is byte for byte the same (for example after a
 * README-only commit), so this is how the pipeline tells the new version from the old.
 */
@Component
class StartedAtInfo implements InfoContributor {

    private final Instant startedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("app", Map.of("started", startedAt.toString()));
    }
}
