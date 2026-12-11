package com.agileflow.board;

import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.NotFoundException;
import com.agileflow.common.UnauthorizedException;
import com.agileflow.member.BoardAccess;
import com.agileflow.member.BoardMember;
import com.agileflow.member.BoardMemberRepository;
import com.agileflow.member.Role;
import com.agileflow.task.TaskRepository;
import com.agileflow.task.TaskResponse;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BoardService {

    static final List<String> DEFAULT_COLUMNS = List.of("To Do", "In Progress", "Done");

    private final BoardRepository boards;
    private final BoardColumnRepository columns;
    private final TaskRepository tasks;
    private final BoardMemberRepository members;
    private final UserRepository users;
    private final BoardAccess access;

    public BoardService(BoardRepository boards, BoardColumnRepository columns, TaskRepository tasks,
            BoardMemberRepository members, UserRepository users, BoardAccess access) {
        this.boards = boards;
        this.columns = columns;
        this.tasks = tasks;
        this.members = members;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<BoardResponse> list(Long userId) {
        return members.findBoardsOf(userId).stream().map(BoardResponse::from).toList();
    }

    /** Repeatable read so columns and tasks come from the same snapshot. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BoardDetailResponse get(Long boardId, Long userId) {
        access.requireMember(boardId, userId);
        Board board = boards.findById(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));

        Map<Long, List<TaskResponse>> tasksByColumn = tasks.findByBoardId(boardId).stream()
                .map(TaskResponse::from)
                .collect(Collectors.groupingBy(TaskResponse::columnId));

        List<BoardDetailResponse.ColumnWithTasks> columnResponses = columns.findByBoardIdOrderByPosition(boardId)
                .stream()
                .map(column -> BoardDetailResponse.ColumnWithTasks.from(column,
                        tasksByColumn.getOrDefault(column.getId(), List.of())))
                .toList();

        return new BoardDetailResponse(board.getId(), board.getName(), board.getDescription(), columnResponses);
    }

    /** The creator becomes the owner. */
    public BoardResponse create(BoardRequest request, Long userId) {
        User owner = users.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
        Board board = boards.save(new Board(request.name(), request.description()));
        columns.saveAll(IntStream.range(0, DEFAULT_COLUMNS.size())
                .mapToObj(i -> new BoardColumn(board, DEFAULT_COLUMNS.get(i), i))
                .toList());
        members.save(new BoardMember(board, owner, Role.OWNER));
        return BoardResponse.from(board);
    }

    public BoardResponse update(Long boardId, BoardRequest request, Long userId) {
        Board board = lock(boardId);
        access.requireOwner(boardId, userId);
        board.update(request.name(), request.description());
        // Flush now so the response carries the new updatedAt.
        return BoardResponse.from(boards.saveAndFlush(board));
    }

    /** Everything on the board is removed by the database's cascading foreign keys. */
    public void delete(Long boardId, Long userId) {
        Board board = lock(boardId);
        access.requireOwner(boardId, userId);
        boards.delete(board);
    }

    private Board lock(Long boardId) {
        return boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }
}
