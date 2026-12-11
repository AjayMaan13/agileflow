package com.agileflow.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
import com.agileflow.column.BoardColumn;
import com.agileflow.common.ForbiddenException;
import com.agileflow.common.NotFoundException;
import com.agileflow.common.UnauthorizedException;
import com.agileflow.member.BoardAccess;
import com.agileflow.task.Task;
import com.agileflow.task.TaskRepository;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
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
class CommentServiceTest {

    private static final Long AUTHOR = 1L;
    private static final Long SOMEONE_ELSE = 2L;

    @Mock
    private BoardRepository boards;
    @Mock
    private TaskRepository tasks;
    @Mock
    private CommentRepository comments;
    @Mock
    private UserRepository users;
    @Mock
    private BoardAccess access;
    @InjectMocks
    private CommentService service;

    private Board board;
    private Task task;
    private User author;
    private Comment comment;

    @BeforeEach
    void setUp() {
        board = new Board("Board", null);
        task = new Task(new BoardColumn(board, "To Do", 0), "Task", null, null, null, 0);
        ReflectionTestUtils.setField(task, "id", 100L);
        author = new User("ada@example.com", "Ada", "hash");
        ReflectionTestUtils.setField(author, "id", AUTHOR);
        comment = new Comment(task, author, "Hello");
    }

    @Test
    void listChecksMembershipBeforeReadingComments() {
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(10L));
        when(comments.findByTaskIdWithAuthors(100L)).thenReturn(List.of(comment));

        assertThat(service.list(100L, AUTHOR)).extracting(CommentResponse::body).containsExactly("Hello");
        verify(access).requireMember(10L, AUTHOR, "Task", 100L);
    }

    @Test
    void outsiderCannotReadComments() {
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(10L));
        doThrow(new NotFoundException("Task", 100L)).when(access).requireMember(10L, SOMEONE_ELSE, "Task", 100L);

        assertThatThrownBy(() -> service.list(100L, SOMEONE_ELSE)).isInstanceOf(NotFoundException.class);
        verify(comments, never()).findByTaskIdWithAuthors(any());
    }

    @Test
    void createSavesTheCommentUnderTheCaller() {
        givenTaskOnBoard();
        when(tasks.findById(100L)).thenReturn(Optional.of(task));
        when(users.findById(AUTHOR)).thenReturn(Optional.of(author));
        when(comments.save(any(Comment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommentResponse response = service.create(100L, new CommentRequest("Looks good"), AUTHOR);

        assertThat(response.body()).isEqualTo("Looks good");
        assertThat(response.authorName()).isEqualTo("Ada");
    }

    @Test
    void outsiderCannotComment() {
        givenTaskOnBoard();
        doThrow(new NotFoundException("Task", 100L)).when(access).requireMember(10L, SOMEONE_ELSE, "Task", 100L);

        assertThatThrownBy(() -> service.create(100L, new CommentRequest("Hi"), SOMEONE_ELSE))
                .isInstanceOf(NotFoundException.class);
        verify(comments, never()).save(any());
    }

    @Test
    void createFailsForAUserWhoNoLongerExists() {
        givenTaskOnBoard();
        when(tasks.findById(100L)).thenReturn(Optional.of(task));
        when(users.findById(AUTHOR)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(100L, new CommentRequest("Hi"), AUTHOR))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void authorDeletesTheirOwnComment() {
        givenCommentOnBoard();

        service.delete(5L, AUTHOR);

        verify(access, never()).requireOwner(any(), any());
        verify(comments).delete(comment);
    }

    @Test
    void anotherMemberCannotDeleteIt() {
        givenCommentOnBoard();
        doThrow(new ForbiddenException("Only the board owner can do that"))
                .when(access).requireOwner(10L, SOMEONE_ELSE);

        assertThatThrownBy(() -> service.delete(5L, SOMEONE_ELSE)).isInstanceOf(ForbiddenException.class);
        verify(comments, never()).delete(any(Comment.class));
    }

    @Test
    void theBoardOwnerCanDeleteAnyComment() {
        givenCommentOnBoard();

        service.delete(5L, SOMEONE_ELSE);

        verify(access).requireOwner(10L, SOMEONE_ELSE);
        verify(comments).delete(comment);
    }

    @Test
    void deletingAnUnknownCommentFails() {
        when(comments.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L, AUTHOR))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Comment 9 not found");
    }

    private void givenTaskOnBoard() {
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(10L));
        when(boards.findByIdForUpdate(10L)).thenReturn(Optional.of(board));
    }

    private void givenCommentOnBoard() {
        when(comments.findById(5L)).thenReturn(Optional.of(comment));
        givenTaskOnBoard();
    }
}
