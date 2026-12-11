package com.agileflow.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.NotFoundException;
import com.agileflow.member.BoardAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Long USER = 7L;

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardColumnRepository columns;
    @Mock
    private TaskRepository tasks;
    @Mock
    private BoardAccess access;
    @InjectMocks
    private TaskService service;

    private Board board;
    private BoardColumn todo;
    private BoardColumn done;
    private Task first;
    private Task second;

    @BeforeEach
    void setUp() {
        board = board(1L);
        todo = column(board, 10L);
        done = column(board, 11L);
        first = task(100L, todo, 0);
        second = task(101L, todo, 1);
    }

    @Test
    void createAppendsToTheColumnWithDefaultPriority() {
        when(columns.findBoardId(10L)).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(columns.findById(10L)).thenReturn(Optional.of(todo));
        when(tasks.findByBoardColumnIdOrderByPosition(10L)).thenReturn(List.of(first, second));
        when(tasks.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = service.create(10L, new TaskRequest("Write docs", null, null, null), USER);

        assertThat(response.position()).isEqualTo(2);
        assertThat(response.priority()).isEqualTo(Priority.MEDIUM);
    }

    @Test
    void moveWithinAColumnReorders() {
        givenTaskOnBoard(second);
        when(columns.findById(10L)).thenReturn(Optional.of(todo));
        when(tasks.findByBoardColumnIdOrderByPosition(10L)).thenReturn(new ArrayList<>(List.of(first, second)));
        when(tasks.saveAndFlush(second)).thenReturn(second);

        service.move(101L, new MoveTaskRequest(10L, 0), USER);

        assertThat(second.getPosition()).isZero();
        assertThat(first.getPosition()).isEqualTo(1);
    }

    @Test
    void moveToAnotherColumnRenumbersBoth() {
        Task shipped = task(102L, done, 0);
        givenTaskOnBoard(first);
        when(columns.findById(11L)).thenReturn(Optional.of(done));
        when(tasks.findByBoardColumnIdOrderByPosition(10L)).thenReturn(new ArrayList<>(List.of(first, second)));
        when(tasks.findByBoardColumnIdOrderByPosition(11L)).thenReturn(new ArrayList<>(List.of(shipped)));
        when(tasks.saveAndFlush(first)).thenReturn(first);

        TaskResponse response = service.move(100L, new MoveTaskRequest(11L, 1), USER);

        assertThat(response.columnId()).isEqualTo(11L);
        assertThat(response.position()).isEqualTo(1);
        assertThat(shipped.getPosition()).isZero();
        assertThat(second.getPosition()).isZero();
    }

    @Test
    void moveToAnotherBoardIsRejected() {
        BoardColumn elsewhere = column(board(2L), 20L);
        givenTaskOnBoard(first);
        when(columns.findById(20L)).thenReturn(Optional.of(elsewhere));

        assertThatThrownBy(() -> service.move(100L, new MoveTaskRequest(20L, 0), USER))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(first.getBoardColumn()).isSameAs(todo);
        verify(tasks, never()).saveAndFlush(any());
    }

    @Test
    void moveToAnInvisibleColumnLooksLikeItDoesNotExist() {
        BoardColumn elsewhere = column(board(2L), 20L);
        givenTaskOnBoard(first);
        when(columns.findById(20L)).thenReturn(Optional.of(elsewhere));
        // The first check (own board) passes; the second (target board) does not.
        doNothing().when(access).requireMember(1L, USER, "Task", 100L);
        doThrow(new NotFoundException("Column", 20L)).when(access).requireMember(2L, USER, "Column", 20L);

        assertThatThrownBy(() -> service.move(100L, new MoveTaskRequest(20L, 0), USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Column 20 not found");
    }

    @Test
    void getByNonMemberNeverLoadsTheTask() {
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(1L));
        doThrow(new NotFoundException("Task", 100L)).when(access).requireMember(1L, USER, "Task", 100L);

        assertThatThrownBy(() -> service.get(100L, USER)).isInstanceOf(NotFoundException.class);
        verify(tasks, never()).findById(any());
    }

    @Test
    void deleteClosesTheGap() {
        givenTaskOnBoard(first);
        when(tasks.findByBoardColumnIdOrderByPosition(10L)).thenReturn(new ArrayList<>(List.of(first, second)));

        service.delete(100L, USER);

        assertThat(second.getPosition()).isZero();
        verify(tasks).delete(first);
    }

    @Test
    void updateUnknownTaskFails() {
        when(tasks.findBoardId(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, new TaskRequest("x", null, null, null), USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Task 9 not found");
    }

    private void givenTaskOnBoard(Task task) {
        when(tasks.findBoardId(task.getId())).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(tasks.findById(task.getId())).thenReturn(Optional.of(task));
    }

    private static Board board(Long id) {
        Board board = new Board("Board", null);
        ReflectionTestUtils.setField(board, "id", id);
        return board;
    }

    private static BoardColumn column(Board board, Long id) {
        BoardColumn column = new BoardColumn(board, "Column", 0);
        ReflectionTestUtils.setField(column, "id", id);
        return column;
    }

    private static Task task(Long id, BoardColumn column, int position) {
        Task task = new Task(column, "Task " + id, null, Priority.LOW, null, position);
        ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    @Test
    void getReturnsATaskToAMember() {
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(1L));
        when(tasks.findById(100L)).thenReturn(Optional.of(first));

        assertThat(service.get(100L, USER).title()).isEqualTo("Task 100");
        verify(access).requireMember(1L, USER, "Task", 100L);
    }

    @Test
    void updateChangesTheFields() {
        givenTaskOnBoard(first);
        when(tasks.saveAndFlush(first)).thenReturn(first);

        TaskResponse response = service.update(100L,
                new TaskRequest("Renamed", "Details", Priority.HIGH, java.time.LocalDate.of(2026, 12, 20)), USER);

        assertThat(response.title()).isEqualTo("Renamed");
        assertThat(response.priority()).isEqualTo(Priority.HIGH);
        assertThat(response.dueDate()).hasToString("2026-12-20");
    }

    @Test
    void updateWithoutAPriorityFallsBackToMedium() {
        givenTaskOnBoard(first);
        when(tasks.saveAndFlush(first)).thenReturn(first);

        TaskResponse response = service.update(100L, new TaskRequest("Same", null, null, null), USER);

        assertThat(response.priority()).isEqualTo(Priority.MEDIUM);
    }

    @Test
    void createInAnUnknownColumnFails() {
        when(columns.findBoardId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(99L, new TaskRequest("x", null, null, null), USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Column 99 not found");
        verify(tasks, never()).save(any());
    }

    @Test
    void nonMemberCannotCreateATask() {
        when(columns.findBoardId(10L)).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        doThrow(new NotFoundException("Column", 10L)).when(access).requireMember(1L, USER, "Column", 10L);

        assertThatThrownBy(() -> service.create(10L, new TaskRequest("x", null, null, null), USER))
                .isInstanceOf(NotFoundException.class);
        verify(tasks, never()).save(any());
    }

    @Test
    void movingToAMissingColumnFails() {
        givenTaskOnBoard(first);
        when(columns.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.move(100L, new MoveTaskRequest(99L, 0), USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Column 99 not found");
    }
}
