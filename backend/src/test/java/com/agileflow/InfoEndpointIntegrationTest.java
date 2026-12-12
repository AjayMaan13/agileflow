package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.WebApplicationContext;

@IntegrationTest
class InfoEndpointIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Test
    void publishesWhenTheAppStartedWithoutASignIn() throws Exception {
        ApiClient.Response info = ApiClient.anonymous(context).get("/actuator/info");

        assertThat(info.status()).isEqualTo(200);
        Instant started = Instant.parse(info.json("$.app.started"));
        assertThat(Duration.between(started, Instant.now())).isBetween(Duration.ofSeconds(-1), Duration.ofMinutes(10));
    }

    @Test
    void keepsTheBuildDetailsToo() throws Exception {
        ApiClient.Response info = ApiClient.anonymous(context).get("/actuator/info");

        assertThat(info.<String>json("$.build.artifact")).isEqualTo("agileflow-backend");
    }
}
