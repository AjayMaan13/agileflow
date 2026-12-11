package com.agileflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Registers real users through the API for integration tests. */
final class TestUsers {

    record TestUser(int id, String email, String token) {
    }

    private TestUsers() {
    }

    static TestUser register(MockMvc mvc) throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        String body = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"name\":\"Test\",\"password\":\"test-password-1\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new TestUser(JsonPath.read(body, "$.user.id"), email, JsonPath.read(body, "$.token"));
    }

    static TestUser register(ApiClient api) throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        ApiClient.Response response = api.post("/api/auth/register",
                "{\"email\":\"" + email + "\",\"name\":\"Test\",\"password\":\"test-password-1\"}");
        if (response.status() != 201) {
            throw new AssertionError("Registration failed with " + response.status() + ": " + response.body());
        }
        return new TestUser(response.json("$.user.id"), email, response.json("$.token"));
    }
}
