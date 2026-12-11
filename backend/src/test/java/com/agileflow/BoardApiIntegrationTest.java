package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Drives the real API against a real PostgreSQL. Needs Docker. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BoardApiIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void signIn() throws Exception {
        MockMvc anonymous = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String token = TestUsers.register(anonymous).token();
        // Every request in these tests is sent as this freshly registered user.
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").header("Authorization", "Bearer " + token))
                .build();
    }

    @Test
    void newBoardStartsWithThreeColumns() throws Exception {
        int boardId = createBoard("Roadmap");

        mvc.perform(get("/api/boards/{id}", boardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Roadmap"))
                .andExpect(jsonPath("$.columns[*].name").value(
                        contains("To Do", "In Progress", "Done")));
    }

    @Test
    void movesTasksWithinAndBetweenColumns() throws Exception {
        int boardId = createBoard("Moves");
        List<Integer> columns = columnIds(boardId);
        int todo = columns.get(0);
        int done = columns.get(2);
        int first = createTask(todo, "first");
        createTask(todo, "second");
        int third = createTask(todo, "third");

        moveTask(third, todo, 0);
        assertThat(taskTitles(boardId, 0)).containsExactly("third", "first", "second");

        moveTask(first, done, 5);
        assertThat(taskTitles(boardId, 0)).containsExactly("third", "second");
        assertThat(taskTitles(boardId, 2)).containsExactly("first");

        mvc.perform(delete("/api/tasks/{id}", third)).andExpect(status().isNoContent());
        mvc.perform(get("/api/boards/{id}", boardId))
                .andExpect(jsonPath("$.columns[0].tasks[0].title").value("second"))
                .andExpect(jsonPath("$.columns[0].tasks[0].position").value(0));
    }

    @Test
    void movesAndDeletesColumns() throws Exception {
        int boardId = createBoard("Columns");
        List<Integer> columns = columnIds(boardId);
        int taskId = createTask(columns.get(0), "goes with its column");

        mvc.perform(json(put("/api/columns/{id}/position", columns.get(2)), "{\"position\":0}"))
                .andExpect(status().isOk());
        assertThat(columnIds(boardId)).containsExactly(columns.get(2), columns.get(0), columns.get(1));

        mvc.perform(delete("/api/columns/{id}", columns.get(0))).andExpect(status().isNoContent());
        assertThat(columnIds(boardId)).containsExactly(columns.get(2), columns.get(1));
        mvc.perform(get("/api/tasks/{id}", taskId)).andExpect(status().isNotFound());
    }

    @Test
    void updatesAndDeletesABoard() throws Exception {
        int boardId = createBoard("Temporary");
        int taskId = createTask(columnIds(boardId).get(0), "short lived");

        mvc.perform(json(put("/api/boards/{id}", boardId), "{\"name\":\"Renamed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"));

        mvc.perform(delete("/api/boards/{id}", boardId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/boards/{id}", boardId)).andExpect(status().isNotFound());
        mvc.perform(get("/api/tasks/{id}", taskId)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsTaskMoveToAnotherBoard() throws Exception {
        int taskId = createTask(columnIds(createBoard("Source")).get(0), "stays put");
        int otherColumn = columnIds(createBoard("Other")).get(0);

        mvc.perform(json(put("/api/tasks/{id}/position", taskId),
                        "{\"columnId\":" + otherColumn + ",\"position\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportsInvalidInputAsProblemDetails() throws Exception {
        mvc.perform(json(post("/api/boards"), "{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        mvc.perform(json(post("/api/boards"), "not json"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/boards/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Board 999999 not found"));
    }

    @Test
    void concurrentTaskCreationKeepsPositionsUnique() throws Exception {
        int boardId = createBoard("Busy");
        int columnId = columnIds(boardId).get(0);
        List<Callable<Integer>> requests = IntStream.range(0, 10)
                .<Callable<Integer>>mapToObj(i -> () -> createTask(columnId, "task " + i))
                .toList();

        try (var executor = Executors.newFixedThreadPool(5)) {
            for (Future<Integer> result : executor.invokeAll(requests)) {
                result.get();
            }
        }

        String board = body(get("/api/boards/{id}", boardId), 200);
        List<Integer> positions = JsonPath.read(board, "$.columns[0].tasks[*].position");
        assertThat(positions).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);
    }

    private int createBoard(String name) throws Exception {
        return JsonPath.read(body(json(post("/api/boards"), "{\"name\":\"" + name + "\"}"), 201), "$.id");
    }

    private int createTask(int columnId, String title) throws Exception {
        return JsonPath.read(body(json(post("/api/columns/{id}/tasks", columnId),
                "{\"title\":\"" + title + "\"}"), 201), "$.id");
    }

    private void moveTask(int taskId, int columnId, int position) throws Exception {
        body(json(put("/api/tasks/{id}/position", taskId),
                "{\"columnId\":" + columnId + ",\"position\":" + position + "}"), 200);
    }

    private List<Integer> columnIds(int boardId) throws Exception {
        return JsonPath.read(body(get("/api/boards/{id}", boardId), 200), "$.columns[*].id");
    }

    private List<String> taskTitles(int boardId, int columnIndex) throws Exception {
        return JsonPath.read(body(get("/api/boards/{id}", boardId), 200),
                "$.columns[" + columnIndex + "].tasks[*].title");
    }

    private String body(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        return mvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String content) {
        return request.contentType(MediaType.APPLICATION_JSON).content(content);
    }
}
