package com.agileflow.column;

import static org.mockito.Mockito.doThrow;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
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
class ColumnServiceTest {

    private static final Long USER = 7L;

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardColumnRepository columns;
    @Mock
    private BoardAccess access;
    @InjectMocks
    private ColumnService service;

    private Board board;
    private BoardColumn first;
    private BoardColumn second;
    private BoardColumn third;

    @BeforeEach
    void setUp() {
        board = new Board("Board", null);
        ReflectionTestUtils.setField(board, "id", 1L);
        first = column(10L, "first", 0);
        second = column(11L, "second", 1);
        third = column(12L, "third", 2);
    }

    @Test
    void createAppendsToTheEnd() {
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(columns.findByBoardIdOrderByPosition(1L)).thenReturn(List.of(first, second, third));
        when(columns.save(any(BoardColumn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ColumnResponse response = service.create(1L, new ColumnRequest("Review"), USER);

        assertThat(response.position()).isEqualTo(3);
        assertThat(response.name()).isEqualTo("Review");
    }

    @Test
    void createOnUnknownBoardFails() {
        when(boards.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(9L, new ColumnRequest("Review"), USER))
                .isInstanceOf(NotFoundException.class);
        verify(columns, never()).save(any());
    }

    @Test
    void moveRenumbersTheOtherColumns() {
        givenColumnOnBoard(third);

        service.move(12L, new MoveColumnRequest(0), USER);

        assertThat(List.of(third, first, second)).extracting(BoardColumn::getPosition).containsExactly(0, 1, 2);
    }

    @Test
    void movePastTheEndPlacesColumnLast() {
        givenColumnOnBoard(first);

        ColumnResponse response = service.move(10L, new MoveColumnRequest(99), USER);

        assertThat(response.position()).isEqualTo(2);
    }

    @Test
    void deleteClosesTheGap() {
        givenColumnOnBoard(first);

        service.delete(10L, USER);

        assertThat(List.of(second, third)).extracting(BoardColumn::getPosition).containsExactly(0, 1);
        verify(columns).delete(first);
    }

    @Test
    void renameUnknownColumnFails() {
        when(columns.findBoardId(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rename(9L, new ColumnRequest("x"), USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Column 9 not found");
    }

    private void givenColumnOnBoard(BoardColumn column) {
        when(columns.findBoardId(column.getId())).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(columns.findById(column.getId())).thenReturn(Optional.of(column));
        when(columns.findByBoardIdOrderByPosition(1L)).thenReturn(new ArrayList<>(List.of(first, second, third)));
    }

    private BoardColumn column(Long id, String name, int position) {
        BoardColumn column = new BoardColumn(board, name, position);
        ReflectionTestUtils.setField(column, "id", id);
        return column;
    }

    @Test
    void renameChangesTheName() {
        when(columns.findBoardId(10L)).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(columns.findById(10L)).thenReturn(Optional.of(first));

        ColumnResponse response = service.rename(10L, new ColumnRequest("Backlog"), USER);

        assertThat(response.name()).isEqualTo("Backlog");
        assertThat(first.getName()).isEqualTo("Backlog");
    }

    @Test
    void nonMemberCannotMoveAColumn() {
        when(columns.findBoardId(10L)).thenReturn(Optional.of(1L));
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        doThrow(new NotFoundException("Column", 10L)).when(access).requireMember(1L, USER, "Column", 10L);

        assertThatThrownBy(() -> service.move(10L, new MoveColumnRequest(2), USER))
                .isInstanceOf(NotFoundException.class);
        verify(columns, never()).findById(any());
    }

    @Test
    void nonMemberCannotAddAColumn() {
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        doThrow(new NotFoundException("Board", 1L)).when(access).requireMember(1L, USER);

        assertThatThrownBy(() -> service.create(1L, new ColumnRequest("Review"), USER))
                .isInstanceOf(NotFoundException.class);
        verify(columns, never()).save(any());
    }

    @Test
    void deleteUnknownColumnFails() {
        when(columns.findBoardId(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L, USER)).isInstanceOf(NotFoundException.class);
        verify(columns, never()).delete(any());
    }
}
