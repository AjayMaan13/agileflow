package com.agileflow.column;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
import com.agileflow.common.NotFoundException;
import com.agileflow.common.Positions;
import com.agileflow.member.BoardAccess;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ColumnService {

    private final BoardRepository boards;
    private final BoardColumnRepository columns;

    private final BoardAccess access;

    public ColumnService(BoardRepository boards, BoardColumnRepository columns, BoardAccess access) {
        this.boards = boards;
        this.columns = columns;
        this.access = access;
    }

    public ColumnResponse create(Long boardId, ColumnRequest request, Long userId) {
        Board board = lockBoard(boardId);
        access.requireMember(boardId, userId);
        int position = columns.findByBoardIdOrderByPosition(boardId).size();
        return ColumnResponse.from(columns.save(new BoardColumn(board, request.name(), position)));
    }

    public ColumnResponse rename(Long columnId, ColumnRequest request, Long userId) {
        lockBoardOf(columnId, userId);
        BoardColumn column = find(columnId);
        column.rename(request.name());
        return ColumnResponse.from(column);
    }

    public ColumnResponse move(Long columnId, MoveColumnRequest request, Long userId) {
        Long boardId = lockBoardOf(columnId, userId);
        BoardColumn column = find(columnId);
        List<BoardColumn> siblings = columns.findByBoardIdOrderByPosition(boardId);
        siblings.remove(column);
        Positions.insert(siblings, column, request.position());
        return ColumnResponse.from(column);
    }

    /** Deleting a column also deletes its tasks. */
    public void delete(Long columnId, Long userId) {
        Long boardId = lockBoardOf(columnId, userId);
        BoardColumn column = find(columnId);
        List<BoardColumn> siblings = columns.findByBoardIdOrderByPosition(boardId);
        siblings.remove(column);
        Positions.renumber(siblings);
        columns.delete(column);
    }

    private BoardColumn find(Long columnId) {
        return columns.findById(columnId).orElseThrow(() -> new NotFoundException("Column", columnId));
    }

    private Board lockBoard(Long boardId) {
        return boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }

    private Long lockBoardOf(Long columnId, Long userId) {
        Long boardId = columns.findBoardId(columnId).orElseThrow(() -> new NotFoundException("Column", columnId));
        lockBoard(boardId);
        access.requireMember(boardId, userId, "Column", columnId);
        return boardId;
    }
}
