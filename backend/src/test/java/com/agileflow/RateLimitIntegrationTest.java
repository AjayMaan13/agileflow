package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Uses a low limit, so it gets its own application context. MockMvc has to be set up the
 * Spring Boot way here, because that is what puts the rate limit filter in front of the app.
 * Needs Docker.
 */
@SpringBootTest(properties = "agileflow.rate-limit.auth-attempts-per-minute=3")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RateLimitIntegrationTest {

    private static final String WRONG_LOGIN = "{\"email\":\"nobody@example.com\",\"password\":\"wrong-password\"}";

    @Autowired
    private MockMvc mvc;

    private MockHttpServletResponse attempt(String path, String address) throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(WRONG_LOGIN)
                .with(r -> {
                    r.setRemoteAddr(address);
                    return r;
                });
        return mvc.perform(request).andReturn().getResponse();
    }

    @Test
    void blocksTooManyAttemptsFromOneAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(attempt("/api/auth/login", "203.0.113.10").getStatus()).isEqualTo(401);
        }

        MockHttpServletResponse blocked = attempt("/api/auth/login", "203.0.113.10");

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(Integer.parseInt(blocked.getHeader("Retry-After"))).isBetween(1, 60);
        assertThat(blocked.getContentAsString()).contains("Too many attempts");
    }

    @Test
    void registrationSharesTheSameAllowance() throws Exception {
        for (int i = 0; i < 3; i++) {
            attempt("/api/auth/login", "203.0.113.20");
        }

        assertThat(attempt("/api/auth/register", "203.0.113.20").getStatus()).isEqualTo(429);
    }

    @Test
    void otherAddressesAreNotAffected() throws Exception {
        for (int i = 0; i < 4; i++) {
            attempt("/api/auth/login", "203.0.113.30");
        }

        assertThat(attempt("/api/auth/login", "203.0.113.31").getStatus()).isEqualTo(401);
    }

    @Test
    void otherEndpointsAreNotLimited() throws Exception {
        for (int i = 0; i < 6; i++) {
            assertThat(mvc.perform(get("/api/boards").with(r -> {
                r.setRemoteAddr("203.0.113.40");
                return r;
            })).andReturn().getResponse().getStatus()).isEqualTo(401);
        }
    }
}
