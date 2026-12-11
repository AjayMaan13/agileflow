package com.agileflow.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.NotFoundException;
import com.agileflow.task.Task;
import com.agileflow.task.TaskRepository;
import com.agileflow.task.TaskResponse;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BoardServiceTest {

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardColumnRepository columns;
    @Mock
    private TaskRepository tasks;
    @InjectMocks
    private BoardService service;
    @Captor
    private ArgumentCaptor<List<BoardColumn>> savedColumns;

    @Test
    void createAddsDefaultColumnsInOrder() {
        when(boards.save(any(Board.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(new BoardRequest("Roadmap", null));

        verify(columns).saveAll(savedColumns.capture());
        assertThat(savedColumns.getValue())
                .extracting(BoardColumn::getName, BoardColumn::getPosition)
                .containsExactly(
                        tuple("To Do", 0),
                        tuple("In Progress", 1),
                        tuple("Done", 2));
    }

    @Test
    void getGroupsTasksUnderTheirColumns() {
        Board board = board(1L);
        BoardColumn todo = column(board, 10L, "To Do", 0);
        BoardColumn done = column(board, 11L, "Done", 1);
        Task task = new Task(done, "Ship it", null, null, null, 0);
        when(boards.findById(1L)).thenReturn(Optional.of(board));
        when(columns.findByBoardIdOrderByPosition(1L)).thenReturn(List.of(todo, done));
        when(tasks.findByBoardId(1L)).thenReturn(List.of(task));

        BoardDetailResponse response = service.get(1L);

        assertThat(response.columns()).hasSize(2);
        assertThat(response.columns().get(0).tasks()).isEmpty();
        assertThat(response.columns().get(1).tasks()).extracting(TaskResponse::title).containsExactly("Ship it");
    }

    @Test
    void getUnknownBoardFails() {
        when(boards.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Board 9 not found");
    }

    @Test
    void updateChangesNameAndDescription() {
        Board board = board(1L);
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(boards.saveAndFlush(board)).thenReturn(board);

        BoardResponse response = service.update(1L, new BoardRequest("New name", "New description"));

        assertThat(response.name()).isEqualTo("New name");
        assertThat(response.description()).isEqualTo("New description");
    }

    @Test
    void deleteUnknownBoardDeletesNothing() {
        when(boards.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(NotFoundException.class);
        verify(boards, never()).delete(any(Board.class));
    }

    private static Board board(Long id) {
        Board board = new Board("Board", null);
        ReflectionTestUtils.setField(board, "id", id);
        return board;
    }

    private static BoardColumn column(Board board, Long id, String name, int position) {
        BoardColumn column = new BoardColumn(board, name, position);
        ReflectionTestUtils.setField(column, "id", id);
        return column;
    }
}
