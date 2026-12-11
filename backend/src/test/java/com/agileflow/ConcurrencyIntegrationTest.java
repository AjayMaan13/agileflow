package com.agileflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.agileflow.ApiClient.Response;
import com.agileflow.TestUsers.TestUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.context.WebApplicationContext;

/** Many requests at once, and long random sequences, against a real database. Needs Docker. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ConcurrencyIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private ApiClient anonymous;
    private ApiClient api;
    private int boardId;
    private List<Integer> columns;

    @BeforeEach
    void createABoard() throws Exception {
        anonymous = ApiClient.anonymous(context);
        TestUser owner = TestUsers.register(anonymous);
        api = anonymous.as(owner);
        boardId = api.post("/api/boards", "{\"name\":\"Busy\"}").json("$.id");
        columns = api.get("/api/boards/{id}", boardId).json("$.columns[*].id");
    }

    @Test
    void oneOfManySimultaneousRegistrationsWins() throws Exception {
        String body = "{\"email\":\"race-" + System.nanoTime() + "@example.com\",\"name\":\"R\","
                + "\"password\":\"test-password-1\"}";

        List<Integer> statuses = inParallel(6, i -> anonymous.post("/api/auth/register", body).status());

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(status -> status == 201)).hasSize(1);
    }

    @Test
    void oneOfManySimultaneousMemberAddsWins() throws Exception {
        TestUser member = TestUsers.register(anonymous);
        String body = "{\"email\":\"" + member.email() + "\"}";

        List<Integer> statuses = inParallel(6, i -> api.post("/api/boards/{id}/members", body, boardId).status());

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(status -> status == 201)).hasSize(1);
        assertThat(api.get("/api/boards/{id}/members", boardId).<List<Object>>json("$")).hasSize(2);
    }

    @Test
    void simultaneousMovesNeverLoseOrDuplicateATask() throws Exception {
        for (int i = 0; i < 12; i++) {
            api.post("/api/columns/{id}/tasks", "{\"title\":\"task " + i + "\"}", columns.get(0));
        }
        List<Integer> taskIds = api.get("/api/boards/{id}", boardId).json("$.columns[0].tasks[*].id");
        Random random = new Random(7);

        List<Integer> statuses = inParallel(taskIds.size(), i -> api.put("/api/tasks/{id}/position",
                "{\"columnId\":" + columns.get(random.nextInt(3)) + ",\"position\":" + random.nextInt(4) + "}",
                taskIds.get(i)).status());

        assertThat(statuses).containsOnly(200);
        Response board = api.get("/api/boards/{id}", boardId);
        assertContiguous(board);
        List<Integer> remaining = board.json("$.columns[*].tasks[*].id");
        assertThat(remaining).containsExactlyInAnyOrderElementsOf(taskIds);
    }

    @Test
    void simultaneousDeletesLeaveNoGaps() throws Exception {
        for (int i = 0; i < 10; i++) {
            api.post("/api/columns/{id}/tasks", "{\"title\":\"task " + i + "\"}", columns.get(0));
        }
        List<Integer> taskIds = api.get("/api/boards/{id}", boardId).json("$.columns[0].tasks[*].id");

        List<Integer> statuses = inParallel(5, i -> api.delete("/api/tasks/{id}", taskIds.get(i * 2)).status());

        assertThat(statuses).containsOnly(204);
        Response board = api.get("/api/boards/{id}", boardId);
        assertContiguous(board);
        assertThat(board.<List<Integer>>json("$.columns[0].tasks[*].id")).hasSize(5);
    }

    /**
     * Applies random changes to a board while mirroring them in a plain in-memory model,
     * and checks after every step that the API shows exactly what the model predicts.
     */
    @Test
    void randomSequencesOfChangesMatchASimpleModel() throws Exception {
        Random random = new Random(42);
        List<Integer> columnOrder = new ArrayList<>(columns);
        Map<Integer, List<Integer>> tasksIn = columns.stream()
                .collect(Collectors.toMap(id -> id, id -> new ArrayList<>()));

        for (int step = 0; step < 120; step++) {
            List<Integer> allTasks = tasksIn.values().stream().flatMap(List::stream).toList();
            int action = allTasks.isEmpty() ? 0 : random.nextInt(10);

            if (action <= 3) { // create at the bottom of a random column
                int column = columnOrder.get(random.nextInt(columnOrder.size()));
                int id = api.post("/api/columns/{id}/tasks", "{\"title\":\"t" + step + "\"}", column).json("$.id");
                tasksIn.get(column).add(id);
            } else if (action <= 7) { // move to a random place, sometimes past the end
                int task = allTasks.get(random.nextInt(allTasks.size()));
                int target = columnOrder.get(random.nextInt(columnOrder.size()));
                int index = random.nextInt(tasksIn.get(target).size() + 3);
                tasksIn.values().forEach(list -> list.remove(Integer.valueOf(task)));
                List<Integer> destination = tasksIn.get(target);
                destination.add(Math.min(index, destination.size()), task);
                assertThat(api.put("/api/tasks/{id}/position",
                        "{\"columnId\":" + target + ",\"position\":" + index + "}", task).status()).isEqualTo(200);
            } else if (action == 8) { // delete
                int task = allTasks.get(random.nextInt(allTasks.size()));
                tasksIn.values().forEach(list -> list.remove(Integer.valueOf(task)));
                assertThat(api.delete("/api/tasks/{id}", task).status()).isEqualTo(204);
            } else { // reorder columns
                int from = random.nextInt(columnOrder.size());
                int to = random.nextInt(columnOrder.size());
                int column = columnOrder.remove(from);
                columnOrder.add(to, column);
                assertThat(api.put("/api/columns/{id}/position", "{\"position\":" + to + "}", column).status())
                        .isEqualTo(200);
            }

            Response board = api.get("/api/boards/{id}", boardId);
            assertContiguous(board);
            assertThat(board.<List<Integer>>json("$.columns[*].id")).as("columns after step %d", step)
                    .isEqualTo(columnOrder);
            for (int i = 0; i < columnOrder.size(); i++) {
                assertThat(board.<List<Integer>>json("$.columns[" + i + "].tasks[*].id"))
                        .as("tasks in column %d after step %d", i, step)
                        .isEqualTo(tasksIn.get(columnOrder.get(i)));
            }
        }
    }

    /** Every column's position, and every task's position within its column, runs 0, 1, 2, ... */
    private static void assertContiguous(Response board) {
        List<Integer> columnPositions = board.json("$.columns[*].position");
        assertThat(columnPositions).isEqualTo(IntStream.range(0, columnPositions.size()).boxed().toList());
        int columnCount = columnPositions.size();
        for (int i = 0; i < columnCount; i++) {
            List<Integer> positions = board.json("$.columns[" + i + "].tasks[*].position");
            assertThat(positions).isEqualTo(IntStream.range(0, positions.size()).boxed().toList());
        }
    }

    private static <T> List<T> inParallel(int count, ThrowingFunction<T> job) throws Exception {
        List<Callable<T>> jobs = IntStream.range(0, count).<Callable<T>>mapToObj(i -> () -> job.apply(i)).toList();
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : executor.invokeAll(jobs)) {
                results.add(future.get());
            }
            return results;
        }
    }

    @FunctionalInterface
    private interface ThrowingFunction<T> {
        T apply(int index) throws Exception;
    }
}
