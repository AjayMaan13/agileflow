package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agileflow.TestUsers.TestUser;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Proves who can reach what. Needs Docker. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SecurityIntegrationTest {

    /** Endpoints that are not about one particular board. */
    private static final Set<String> NOT_BOARD_SCOPED = Set.of(
            "POST /api/auth/register", "POST /api/auth/login", "GET /api/auth/me",
            "GET /api/boards", "POST /api/boards");

    /** One request against a board's data. */
    private record Call(HttpMethod method, String pattern, String body, Object... ids) {
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private MockMvc mvc;
    private TestUser owner;
    private int boardId;
    private int columnId;
    private int taskId;
    private int commentId;

    @BeforeEach
    void createABoardWithData() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = TestUsers.register(mvc);
        boardId = id(as(owner, HttpMethod.POST, "/api/boards", "{\"name\":\"Private\"}", 201));
        columnId = JsonPath.read(as(owner, HttpMethod.GET, "/api/boards/{id}", null, 200, boardId), "$.columns[0].id");
        taskId = id(as(owner, HttpMethod.POST, "/api/columns/{id}/tasks", "{\"title\":\"Secret\"}", 201, columnId));
        commentId = id(as(owner, HttpMethod.POST, "/api/tasks/{id}/comments", "{\"body\":\"Hidden\"}", 201, taskId));
    }

    @Test
    void everyEndpointExceptRegisterAndLoginNeedsAToken() throws Exception {
        for (String endpoint : apiEndpoints()) {
            if (endpoint.equals("POST /api/auth/register") || endpoint.equals("POST /api/auth/login")) {
                continue;
            }
            String[] parts = endpoint.split(" ");
            String path = parts[1].replaceAll("\\{\\w+}", "1");
            int status = mvc.perform(request(HttpMethod.valueOf(parts[0]), path))
                    .andReturn().getResponse().getStatus();
            assertThat(status).as(endpoint).isEqualTo(401);
        }
    }

    @Test
    void outsidersGetNotFoundOnEveryBoardEndpoint() throws Exception {
        TestUser outsider = TestUsers.register(mvc);
        List<Call> calls = boardCalls(outsider);

        // Fails when an endpoint is added without being listed here.
        Set<String> covered = calls.stream()
                .map(call -> call.method() + " " + call.pattern())
                .collect(Collectors.toSet());
        Set<String> boardScoped = new HashSet<>(apiEndpoints());
        boardScoped.removeAll(NOT_BOARD_SCOPED);
        assertThat(covered).isEqualTo(boardScoped);

        for (Call call : calls) {
            as(outsider, call.method(), call.pattern(), call.body(), 404, call.ids());
        }

        assertThat(as(outsider, HttpMethod.GET, "/api/boards", null, 200)).isEqualTo("[]");
        as(owner, HttpMethod.GET, "/api/tasks/{id}", null, 200, taskId);
    }

    @Test
    void membersWorkOnTheBoardButCannotRunIt() throws Exception {
        TestUser member = addMember();

        as(member, HttpMethod.GET, "/api/boards/{id}", null, 200, boardId);
        as(member, HttpMethod.PUT, "/api/tasks/{id}", "{\"title\":\"Edited\"}", 200, taskId);
        as(member, HttpMethod.GET, "/api/boards/{id}/members", null, 200, boardId);

        as(member, HttpMethod.PUT, "/api/boards/{id}", "{\"name\":\"Mine\"}", 403, boardId);
        as(member, HttpMethod.DELETE, "/api/boards/{id}", null, 403, boardId);
        as(member, HttpMethod.POST, "/api/boards/{id}/members", "{\"email\":\"a@example.com\"}", 403, boardId);
        as(member, HttpMethod.DELETE, "/api/boards/{id}/members/{userId}", null, 403, boardId, owner.id());
    }

    @Test
    void leavingABoardRemovesAccess() throws Exception {
        TestUser member = addMember();

        as(member, HttpMethod.DELETE, "/api/boards/{id}/members/{userId}", null, 204, boardId, member.id());

        as(member, HttpMethod.GET, "/api/boards/{id}", null, 404, boardId);
    }

    @Test
    void commentsAreDeletedByTheirAuthorOrTheOwner() throws Exception {
        TestUser member = addMember();
        int membersComment = id(as(member, HttpMethod.POST, "/api/tasks/{id}/comments",
                "{\"body\":\"Mine\"}", 201, taskId));

        as(member, HttpMethod.DELETE, "/api/comments/{id}", null, 403, commentId);
        as(owner, HttpMethod.DELETE, "/api/comments/{id}", null, 204, membersComment);
        as(owner, HttpMethod.DELETE, "/api/comments/{id}", null, 204, commentId);
        assertThat(as(member, HttpMethod.GET, "/api/tasks/{id}/comments", null, 200, taskId)).isEqualTo("[]");
    }

    @Test
    void rejectsForgedAndExpiredTokens() throws Exception {
        String tampered = owner.token().substring(0, owner.token().lastIndexOf('.') + 1) + "A".repeat(43);
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        JwtClaimsSet.builder()
                                .issuer("agileflow")
                                .subject(String.valueOf(owner.id()))
                                .issuedAt(Instant.now().minusSeconds(7200))
                                .expiresAt(Instant.now().minusSeconds(3600))
                                .build()))
                .getTokenValue();

        for (String token : List.of(tampered, expired, "not-a-token")) {
            mvc.perform(get("/api/boards").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void registersAndLogsIn() throws Exception {
        String credentials = "{\"email\":\"" + owner.email().toUpperCase() + "\",\"password\":\"test-password-1\"}";
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials.replace("test-password-1", "wrong-password")))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials.replace("{", "{\"name\":\"Again\",")))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"short@example.com\",\"name\":\"S\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());

        assertThat(as(owner, HttpMethod.GET, "/api/auth/me", null, 200)).contains(owner.email());
    }

    @Test
    void healthCheckStaysPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private List<Call> boardCalls(TestUser caller) {
        String name = "{\"name\":\"x\"}";
        String task = "{\"title\":\"x\"}";
        List<Call> calls = new ArrayList<>();
        calls.add(new Call(HttpMethod.GET, "/api/boards/{boardId}", null, boardId));
        calls.add(new Call(HttpMethod.PUT, "/api/boards/{boardId}", name, boardId));
        calls.add(new Call(HttpMethod.DELETE, "/api/boards/{boardId}", null, boardId));
        calls.add(new Call(HttpMethod.GET, "/api/boards/{boardId}/members", null, boardId));
        calls.add(new Call(HttpMethod.POST, "/api/boards/{boardId}/members",
                "{\"email\":\"" + caller.email() + "\"}", boardId));
        calls.add(new Call(HttpMethod.DELETE, "/api/boards/{boardId}/members/{userId}", null, boardId, owner.id()));
        calls.add(new Call(HttpMethod.POST, "/api/boards/{boardId}/columns", name, boardId));
        calls.add(new Call(HttpMethod.PUT, "/api/columns/{columnId}", name, columnId));
        calls.add(new Call(HttpMethod.PUT, "/api/columns/{columnId}/position", "{\"position\":0}", columnId));
        calls.add(new Call(HttpMethod.DELETE, "/api/columns/{columnId}", null, columnId));
        calls.add(new Call(HttpMethod.POST, "/api/columns/{columnId}/tasks", task, columnId));
        calls.add(new Call(HttpMethod.GET, "/api/tasks/{taskId}", null, taskId));
        calls.add(new Call(HttpMethod.PUT, "/api/tasks/{taskId}", task, taskId));
        calls.add(new Call(HttpMethod.PUT, "/api/tasks/{taskId}/position",
                "{\"columnId\":" + columnId + ",\"position\":0}", taskId));
        calls.add(new Call(HttpMethod.DELETE, "/api/tasks/{taskId}", null, taskId));
        calls.add(new Call(HttpMethod.GET, "/api/tasks/{taskId}/comments", null, taskId));
        calls.add(new Call(HttpMethod.POST, "/api/tasks/{taskId}/comments", "{\"body\":\"x\"}", taskId));
        calls.add(new Call(HttpMethod.DELETE, "/api/comments/{commentId}", null, commentId));
        return calls;
    }

    /** Every "METHOD /api/..." the application actually serves. */
    private Set<String> apiEndpoints() {
        return mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPathPatternsCondition().getPatternValues().stream()
                        .filter(path -> path.startsWith("/api/"))
                        .flatMap(path -> info.getMethodsCondition().getMethods().stream()
                                .map(method -> method.name() + " " + path)))
                .collect(Collectors.toSet());
    }

    private TestUser addMember() throws Exception {
        TestUser member = TestUsers.register(mvc);
        as(owner, HttpMethod.POST, "/api/boards/{id}/members",
                "{\"email\":\"" + member.email() + "\"}", 201, boardId);
        return member;
    }

    private String as(TestUser user, HttpMethod method, String path, String body, int expected, Object... ids)
            throws Exception {
        var builder = request(method, path, ids).header("Authorization", "Bearer " + user.token());
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mvc.perform(builder).andReturn().getResponse();
        assertThat(response.getStatus()).as(method + " " + path).isEqualTo(expected);
        return response.getContentAsString();
    }

    private static int id(String json) {
        return JsonPath.read(json, "$.id");
    }
}
