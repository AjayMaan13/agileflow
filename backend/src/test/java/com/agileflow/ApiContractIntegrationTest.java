package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.agileflow.ApiClient.Response;
import com.agileflow.TestUsers.TestUser;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;

/** What callers see for bad input, odd requests and edge cases. Needs Docker. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ApiContractIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private ApiClient anonymous;
    private ApiClient api;
    private TestUser owner;
    private int boardId;
    private List<Integer> columns;

    @BeforeEach
    void createABoard() throws Exception {
        anonymous = ApiClient.anonymous(context);
        owner = TestUsers.register(anonymous);
        api = anonymous.as(owner);
        boardId = api.post("/api/boards", "{\"name\":\"Contract\"}").json("$.id");
        columns = api.get("/api/boards/{id}", boardId).json("$.columns[*].id");
    }

    // ---- input validation -------------------------------------------------

    @Test
    void rejectsATaskTitleThatIsTooLong() throws Exception {
        Response response = api.post("/api/columns/{id}/tasks",
                "{\"title\":\"" + "x".repeat(201) + "\"}", columns.get(0));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<String>json("$.errors.title")).contains("200");
    }

    @Test
    void rejectsAnUnknownPriority() throws Exception {
        Response response = api.post("/api/columns/{id}/tasks",
                "{\"title\":\"x\",\"priority\":\"URGENT\"}", columns.get(0));

        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    void rejectsANegativePosition() throws Exception {
        Response response = api.put("/api/columns/{id}/position", "{\"position\":-1}", columns.get(0));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<String>json("$.errors.position")).isNotBlank();
    }

    @Test
    void rejectsAMissingPosition() throws Exception {
        assertThat(api.put("/api/columns/{id}/position", "{}", columns.get(0)).status()).isEqualTo(400);
    }

    @Test
    void reportsEveryInvalidFieldAtOnce() throws Exception {
        Response response = anonymous.post("/api/auth/register", "{\"email\":\"nope\",\"name\":\"\",\"password\":\"x\"}");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<java.util.Map<String, String>>json("$.errors")).containsKeys("email", "name", "password");
    }

    @Test
    void rejectsAnIdThatIsNotANumber() throws Exception {
        assertThat(api.get("/api/boards/{id}", "abc").status()).isEqualTo(400);
    }

    @Test
    void rejectsAnUnsupportedMethodAndContentType() throws Exception {
        assertThat(api.send(HttpMethod.PATCH, "/api/boards", "{}").status()).isEqualTo(405);
        assertThat(api.sendText(HttpMethod.POST, "/api/boards", "name=x").status()).isEqualTo(415);
    }

    @Test
    void answersUnknownPathsWithNotFound() throws Exception {
        assertThat(api.get("/api/nothing-here").status()).isEqualTo(404);
    }

    // ---- ordering edge cases ----------------------------------------------

    @Test
    void movingPastTheEndPutsTheTaskLast() throws Exception {
        int first = createTask(columns.get(0), "first");
        createTask(columns.get(0), "second");

        Response moved = api.put("/api/tasks/{id}/position",
                "{\"columnId\":" + columns.get(0) + ",\"position\":500}", first);

        assertThat(moved.status()).isEqualTo(200);
        assertThat(moved.<Integer>json("$.position")).isEqualTo(1);
        assertThat(taskTitles(0)).containsExactly("second", "first");
    }

    @Test
    void movingATaskToWhereItAlreadyIsChangesNothing() throws Exception {
        createTask(columns.get(0), "a");
        int b = createTask(columns.get(0), "b");
        createTask(columns.get(0), "c");

        Response moved = api.put("/api/tasks/{id}/position",
                "{\"columnId\":" + columns.get(0) + ",\"position\":1}", b);

        assertThat(moved.status()).isEqualTo(200);
        assertThat(taskTitles(0)).containsExactly("a", "b", "c");
    }

    @Test
    void movingATaskIntoAnEmptyColumnWorks() throws Exception {
        int task = createTask(columns.get(0), "only");

        api.put("/api/tasks/{id}/position", "{\"columnId\":" + columns.get(2) + ",\"position\":0}", task);

        assertThat(taskTitles(0)).isEmpty();
        assertThat(taskTitles(2)).containsExactly("only");
    }

    @Test
    void movingToAColumnThatDoesNotExistFails() throws Exception {
        int task = createTask(columns.get(0), "stays");

        Response response = api.put("/api/tasks/{id}/position", "{\"columnId\":999999,\"position\":0}", task);

        assertThat(response.status()).isEqualTo(404);
        assertThat(taskTitles(0)).containsExactly("stays");
    }

    @Test
    void deletingEveryColumnLeavesAnEmptyBoardThatStillWorks() throws Exception {
        for (int column : columns) {
            assertThat(api.delete("/api/columns/{id}", column).status()).isEqualTo(204);
        }
        assertThat(api.get("/api/boards/{id}", boardId).<List<Object>>json("$.columns")).isEmpty();

        Response added = api.post("/api/boards/{id}/columns", "{\"name\":\"Fresh\"}", boardId);

        assertThat(added.status()).isEqualTo(201);
        assertThat(added.<Integer>json("$.position")).isZero();
    }

    @Test
    void renamesAColumnAndReturnsTheNewName() throws Exception {
        Response response = api.put("/api/columns/{id}", "{\"name\":\"Backlog\"}", columns.get(0));

        assertThat(response.status()).isEqualTo(200);
        assertThat(api.get("/api/boards/{id}", boardId).<String>json("$.columns[0].name")).isEqualTo("Backlog");
    }

    @Test
    void keepsTaskDetailsAndDefaultsThePriority() throws Exception {
        Response created = api.post("/api/columns/{id}/tasks",
                "{\"title\":\"Details\",\"description\":\"Why\",\"dueDate\":\"2026-12-20\"}", columns.get(0));

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.<String>json("$.priority")).isEqualTo("MEDIUM");
        Response fetched = api.get("/api/tasks/{id}", created.<Integer>json("$.id"));
        assertThat(fetched.<String>json("$.dueDate")).isEqualTo("2026-12-20");
        assertThat(fetched.<String>json("$.description")).isEqualTo("Why");
    }

    // ---- members ------------------------------------------------------------

    @Test
    void addingTheSameMemberTwiceIsAConflict() throws Exception {
        TestUser member = TestUsers.register(anonymous);
        String body = "{\"email\":\"" + member.email() + "\"}";

        assertThat(api.post("/api/boards/{id}/members", body, boardId).status()).isEqualTo(201);
        assertThat(api.post("/api/boards/{id}/members", body, boardId).status()).isEqualTo(409);
    }

    @Test
    void addingAnUnregisteredEmailIsNotFound() throws Exception {
        Response response = api.post("/api/boards/{id}/members", "{\"email\":\"ghost@example.com\"}", boardId);

        assertThat(response.status()).isEqualTo(404);
    }

    @Test
    void theOwnerCannotLeaveButCanRemoveMembers() throws Exception {
        TestUser member = TestUsers.register(anonymous);
        api.post("/api/boards/{id}/members", "{\"email\":\"" + member.email() + "\"}", boardId);

        assertThat(api.delete("/api/boards/{id}/members/{userId}", boardId, owner.id()).status()).isEqualTo(400);
        assertThat(api.delete("/api/boards/{id}/members/{userId}", boardId, member.id()).status()).isEqualTo(204);
        assertThat(anonymous.as(member).get("/api/boards/{id}", boardId).status()).isEqualTo(404);
    }

    @Test
    void removingSomeoneWhoIsNotOnTheBoardIsNotFound() throws Exception {
        TestUser stranger = TestUsers.register(anonymous);

        assertThat(api.delete("/api/boards/{id}/members/{userId}", boardId, stranger.id()).status()).isEqualTo(404);
    }

    // ---- accounts -----------------------------------------------------------

    @Test
    void failedLoginsGiveTheSameAnswerForUnknownEmailsAndWrongPasswords() throws Exception {
        Response unknown = anonymous.post("/api/auth/login",
                "{\"email\":\"nobody@example.com\",\"password\":\"test-password-1\"}");
        Response wrong = anonymous.post("/api/auth/login",
                "{\"email\":\"" + owner.email() + "\",\"password\":\"not-the-password\"}");

        assertThat(unknown.status()).isEqualTo(401);
        assertThat(wrong.status()).isEqualTo(401);
        assertThat(unknown.<String>json("$.detail")).isEqualTo(wrong.<String>json("$.detail"));
    }

    @Test
    void rejectsAPasswordTooLongForBcrypt() throws Exception {
        Response response = anonymous.post("/api/auth/register",
                "{\"email\":\"long@example.com\",\"name\":\"Long\",\"password\":\"" + "é".repeat(40) + "\"}");

        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    void aTokenStopsWorkingWhenItsUserIsDeleted() throws Exception {
        TestUser doomed = TestUsers.register(anonymous);
        jdbc.update("delete from users where id = ?", doomed.id());
        ApiClient asDoomed = anonymous.as(doomed);

        assertThat(asDoomed.get("/api/auth/me").status()).isEqualTo(401);
        assertThat(asDoomed.post("/api/boards", "{\"name\":\"Ghost\"}").status()).isEqualTo(401);
        assertThat(asDoomed.get("/api/boards").<List<Object>>json("$")).isEmpty();
    }

    @Test
    void deletingAUserRemovesTheirMembershipsAndComments() throws Exception {
        TestUser member = TestUsers.register(anonymous);
        api.post("/api/boards/{id}/members", "{\"email\":\"" + member.email() + "\"}", boardId);
        int task = createTask(columns.get(0), "discussed");
        anonymous.as(member).post("/api/tasks/{id}/comments", "{\"body\":\"hi\"}", task);

        jdbc.update("delete from users where id = ?", member.id());

        assertThat(api.get("/api/boards/{id}/members", boardId).<List<Object>>json("$")).hasSize(1);
        assertThat(api.get("/api/tasks/{id}/comments", task).<List<Object>>json("$")).isEmpty();
    }

    // ---- comments -----------------------------------------------------------

    @Test
    void rejectsBlankAndOversizedComments() throws Exception {
        int task = createTask(columns.get(0), "t");

        assertThat(api.post("/api/tasks/{id}/comments", "{\"body\":\" \"}", task).status()).isEqualTo(400);
        assertThat(api.post("/api/tasks/{id}/comments", "{\"body\":\"" + "x".repeat(2001) + "\"}", task).status())
                .isEqualTo(400);
    }

    @Test
    void listsCommentsOldestFirstWithTheirAuthors() throws Exception {
        int task = createTask(columns.get(0), "t");
        api.post("/api/tasks/{id}/comments", "{\"body\":\"first\"}", task);
        api.post("/api/tasks/{id}/comments", "{\"body\":\"second\"}", task);

        Response comments = api.get("/api/tasks/{id}/comments", task);

        assertThat(comments.<List<String>>json("$[*].body")).containsExactly("first", "second");
        assertThat(comments.<String>json("$[0].authorName")).isEqualTo("Test");
    }

    private int createTask(int columnId, String title) throws Exception {
        return api.post("/api/columns/{id}/tasks", "{\"title\":\"" + title + "\"}", columnId).json("$.id");
    }

    private List<String> taskTitles(int columnIndex) throws Exception {
        return api.get("/api/boards/{id}", boardId).json("$.columns[" + columnIndex + "].tasks[*].title");
    }
}
