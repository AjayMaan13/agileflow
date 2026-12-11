package com.agileflow.board;

import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.NotFoundException;
import com.agileflow.task.TaskRepository;
import com.agileflow.task.TaskResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.data.domain.Sort;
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

    public BoardService(BoardRepository boards, BoardColumnRepository columns, TaskRepository tasks) {
        this.boards = boards;
        this.columns = columns;
        this.tasks = tasks;
    }

    @Transactional(readOnly = true)
    public List<BoardResponse> list() {
        return boards.findAll(Sort.by("id")).stream().map(BoardResponse::from).toList();
    }

    /** Repeatable read so columns and tasks come from the same snapshot. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BoardDetailResponse get(Long boardId) {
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

    public BoardResponse create(BoardRequest request) {
        Board board = boards.save(new Board(request.name(), request.description()));
        columns.saveAll(IntStream.range(0, DEFAULT_COLUMNS.size())
                .mapToObj(i -> new BoardColumn(board, DEFAULT_COLUMNS.get(i), i))
                .toList());
        return BoardResponse.from(board);
    }

    public BoardResponse update(Long boardId, BoardRequest request) {
        Board board = lock(boardId);
        board.update(request.name(), request.description());
        // Flush now so the response carries the new updatedAt.
        return BoardResponse.from(boards.saveAndFlush(board));
    }

    /** Columns and tasks are removed by the database's cascading foreign keys. */
    public void delete(Long boardId) {
        boards.delete(lock(boardId));
    }

    private Board lock(Long boardId) {
        return boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }
}
