package com.agileflow.comment;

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
import com.agileflow.member.BoardAccess;
import com.agileflow.task.Task;
import com.agileflow.task.TaskRepository;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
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

    private Comment comment;

    @BeforeEach
    void setUp() {
        Board board = new Board("Board", null);
        Task task = new Task(new BoardColumn(board, "To Do", 0), "Task", null, null, null, 0);
        ReflectionTestUtils.setField(task, "id", 100L);
        User author = new User("ada@example.com", "Ada", "hash");
        ReflectionTestUtils.setField(author, "id", AUTHOR);
        comment = new Comment(task, author, "Hello");

        when(comments.findById(5L)).thenReturn(Optional.of(comment));
        when(tasks.findBoardId(100L)).thenReturn(Optional.of(10L));
        when(boards.findByIdForUpdate(10L)).thenReturn(Optional.of(board));
    }

    @Test
    void authorDeletesTheirOwnComment() {
        service.delete(5L, AUTHOR);

        verify(access, never()).requireOwner(any(), any());
        verify(comments).delete(comment);
    }

    @Test
    void anotherMemberCannotDeleteIt() {
        doThrow(new ForbiddenException("Only the board owner can do that"))
                .when(access).requireOwner(10L, SOMEONE_ELSE);

        assertThatThrownBy(() -> service.delete(5L, SOMEONE_ELSE)).isInstanceOf(ForbiddenException.class);
        verify(comments, never()).delete(any(Comment.class));
    }
}
