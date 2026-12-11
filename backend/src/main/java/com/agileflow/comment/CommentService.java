package com.agileflow.comment;

import com.agileflow.board.BoardRepository;
import com.agileflow.common.NotFoundException;
import com.agileflow.common.UnauthorizedException;
import com.agileflow.member.BoardAccess;
import com.agileflow.task.Task;
import com.agileflow.task.TaskRepository;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CommentService {

    private final BoardRepository boards;
    private final TaskRepository tasks;
    private final CommentRepository comments;
    private final UserRepository users;
    private final BoardAccess access;

    public CommentService(BoardRepository boards, TaskRepository tasks, CommentRepository comments,
            UserRepository users, BoardAccess access) {
        this.boards = boards;
        this.tasks = tasks;
        this.comments = comments;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long taskId, Long userId) {
        access.requireMember(boardOf(taskId), userId, "Task", taskId);
        return comments.findByTaskIdWithAuthors(taskId).stream().map(CommentResponse::from).toList();
    }

    public CommentResponse create(Long taskId, CommentRequest request, Long userId) {
        Long boardId = boardOf(taskId);
        lock(boardId);
        access.requireMember(boardId, userId, "Task", taskId);
        Task task = tasks.findById(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
        User author = users.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
        return CommentResponse.from(comments.save(new Comment(task, author, request.body())));
    }

    /** Authors delete their own comments; the board owner can delete any. */
    public void delete(Long commentId, Long userId) {
        Comment comment = comments.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Comment", commentId));
        Long boardId = boardOf(comment.getTask().getId());
        lock(boardId);
        access.requireMember(boardId, userId, "Comment", commentId);
        if (!comment.getAuthor().getId().equals(userId)) {
            access.requireOwner(boardId, userId);
        }
        comments.delete(comment);
    }

    private Long boardOf(Long taskId) {
        return tasks.findBoardId(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
    }

    private void lock(Long boardId) {
        boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }
}
