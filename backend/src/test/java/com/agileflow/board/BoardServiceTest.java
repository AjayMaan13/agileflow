package com.agileflow.board;

import com.agileflow.common.UnauthorizedException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.ForbiddenException;
import com.agileflow.common.NotFoundException;
import com.agileflow.member.BoardAccess;
import com.agileflow.member.BoardMember;
import com.agileflow.member.BoardMemberRepository;
import com.agileflow.member.Role;
import com.agileflow.task.Task;
import com.agileflow.task.TaskRepository;
import com.agileflow.task.TaskResponse;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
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

    private static final Long USER = 7L;

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardColumnRepository columns;
    @Mock
    private TaskRepository tasks;
    @Mock
    private BoardMemberRepository members;
    @Mock
    private UserRepository users;
    @Mock
    private BoardAccess access;
    @InjectMocks
    private BoardService service;
    @Captor
    private ArgumentCaptor<List<BoardColumn>> savedColumns;
    @Captor
    private ArgumentCaptor<BoardMember> savedMember;

    @Test
    void createAddsDefaultColumnsInOrder() {
        when(users.findById(USER)).thenReturn(Optional.of(user()));
        when(boards.save(any(Board.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(new BoardRequest("Roadmap", null), USER);

        verify(columns).saveAll(savedColumns.capture());
        assertThat(savedColumns.getValue())
                .extracting(BoardColumn::getName, BoardColumn::getPosition)
                .containsExactly(
                        tuple("To Do", 0),
                        tuple("In Progress", 1),
                        tuple("Done", 2));
    }

    @Test
    void createMakesTheCreatorTheOwner() {
        User creator = user();
        when(users.findById(USER)).thenReturn(Optional.of(creator));
        when(boards.save(any(Board.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(new BoardRequest("Roadmap", null), USER);

        verify(members).save(savedMember.capture());
        assertThat(savedMember.getValue().getUser()).isSameAs(creator);
        assertThat(savedMember.getValue().getRole()).isEqualTo(Role.OWNER);
    }

    @Test
    void listReturnsOnlyTheCallersBoards() {
        when(members.findBoardsOf(USER)).thenReturn(List.of(board(1L)));

        assertThat(service.list(USER)).extracting(BoardResponse::id).containsExactly(1L);
    }

    @Test
    void getByNonMemberNeverLoadsTheBoard() {
        doThrow(new NotFoundException("Board", 1L)).when(access).requireMember(1L, USER);

        assertThatThrownBy(() -> service.get(1L, USER)).isInstanceOf(NotFoundException.class);
        verify(boards, never()).findById(any());
    }

    @Test
    void updateByNonOwnerChangesNothing() {
        Board board = board(1L);
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        doThrow(new ForbiddenException("Only the board owner can do that")).when(access).requireOwner(1L, USER);

        assertThatThrownBy(() -> service.update(1L, new BoardRequest("Hijacked", null), USER))
                .isInstanceOf(ForbiddenException.class);
        assertThat(board.getName()).isEqualTo("Board");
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

        BoardDetailResponse response = service.get(1L, USER);

        assertThat(response.columns()).hasSize(2);
        assertThat(response.columns().get(0).tasks()).isEmpty();
        assertThat(response.columns().get(1).tasks()).extracting(TaskResponse::title).containsExactly("Ship it");
    }

    @Test
    void getUnknownBoardFails() {
        when(boards.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L, USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Board 9 not found");
    }

    @Test
    void updateChangesNameAndDescription() {
        Board board = board(1L);
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        when(boards.saveAndFlush(board)).thenReturn(board);

        BoardResponse response = service.update(1L, new BoardRequest("New name", "New description"), USER);

        assertThat(response.name()).isEqualTo("New name");
        assertThat(response.description()).isEqualTo("New description");
    }

    @Test
    void deleteUnknownBoardDeletesNothing() {
        when(boards.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L, USER)).isInstanceOf(NotFoundException.class);
        verify(boards, never()).delete(any(Board.class));
    }

    private static Board board(Long id) {
        Board board = new Board("Board", null);
        ReflectionTestUtils.setField(board, "id", id);
        return board;
    }

    private static User user() {
        return new User("owner@example.com", "Owner", "hash");
    }

    private static BoardColumn column(Board board, Long id, String name, int position) {
        BoardColumn column = new BoardColumn(board, name, position);
        ReflectionTestUtils.setField(column, "id", id);
        return column;
    }

    @Test
    void ownerDeletesTheBoard() {
        Board board = board(1L);
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));

        service.delete(1L, USER);

        verify(access).requireOwner(1L, USER);
        verify(boards).delete(board);
    }

    @Test
    void nonOwnerCannotDeleteTheBoard() {
        Board board = board(1L);
        when(boards.findByIdForUpdate(1L)).thenReturn(Optional.of(board));
        doThrow(new ForbiddenException("Only the board owner can do that")).when(access).requireOwner(1L, USER);

        assertThatThrownBy(() -> service.delete(1L, USER)).isInstanceOf(ForbiddenException.class);
        verify(boards, never()).delete(any(Board.class));
    }

    @Test
    void createFailsForAUserWhoNoLongerExists() {
        when(users.findById(USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new BoardRequest("Roadmap", null), USER))
                .isInstanceOf(UnauthorizedException.class);
        verify(boards, never()).save(any());
    }
}
