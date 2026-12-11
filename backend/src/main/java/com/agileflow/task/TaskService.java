package com.agileflow.task;

import com.agileflow.board.BoardRepository;
import com.agileflow.column.BoardColumn;
import com.agileflow.column.BoardColumnRepository;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.NotFoundException;
import com.agileflow.common.Positions;
import com.agileflow.member.BoardAccess;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskService {

    private final BoardRepository boards;
    private final BoardColumnRepository columns;
    private final TaskRepository tasks;

    private final BoardAccess access;

    public TaskService(BoardRepository boards, BoardColumnRepository columns, TaskRepository tasks,
            BoardAccess access) {
        this.boards = boards;
        this.columns = columns;
        this.tasks = tasks;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public TaskResponse get(Long taskId, Long userId) {
        Long boardId = tasks.findBoardId(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
        access.requireMember(boardId, userId, "Task", taskId);
        return TaskResponse.from(find(taskId));
    }

    /** New tasks go to the bottom of the column. */
    public TaskResponse create(Long columnId, TaskRequest request, Long userId) {
        Long boardId = columns.findBoardId(columnId).orElseThrow(() -> new NotFoundException("Column", columnId));
        lockBoard(boardId);
        access.requireMember(boardId, userId, "Column", columnId);
        BoardColumn column = findColumn(columnId);
        int position = tasks.findByBoardColumnIdOrderByPosition(columnId).size();
        Task task = new Task(column, request.title(), request.description(), request.priority(),
                request.dueDate(), position);
        return TaskResponse.from(tasks.save(task));
    }

    public TaskResponse update(Long taskId, TaskRequest request, Long userId) {
        lockBoardOf(taskId, userId);
        Task task = find(taskId);
        task.update(request.title(), request.description(), request.priority(), request.dueDate());
        return TaskResponse.from(tasks.saveAndFlush(task));
    }

    /** Reorders within a column, or moves to another column on the same board. */
    public TaskResponse move(Long taskId, MoveTaskRequest request, Long userId) {
        Long boardId = lockBoardOf(taskId, userId);
        Task task = find(taskId);
        BoardColumn target = findColumn(request.columnId());
        if (!target.getBoard().getId().equals(boardId)) {
            // Don't confirm that a column exists on a board the caller cannot see.
            access.requireMember(target.getBoard().getId(), userId, "Column", target.getId());
            throw new InvalidRequestException("A task can only move to a column on the same board");
        }

        Long sourceColumnId = task.getBoardColumn().getId();
        List<Task> source = tasks.findByBoardColumnIdOrderByPosition(sourceColumnId);
        source.remove(task);

        List<Task> destination = source;
        if (!sourceColumnId.equals(target.getId())) {
            Positions.renumber(source);
            destination = tasks.findByBoardColumnIdOrderByPosition(target.getId());
            task.moveTo(target);
        }
        Positions.insert(destination, task, request.position());
        return TaskResponse.from(tasks.saveAndFlush(task));
    }

    public void delete(Long taskId, Long userId) {
        lockBoardOf(taskId, userId);
        Task task = find(taskId);
        List<Task> siblings = tasks.findByBoardColumnIdOrderByPosition(task.getBoardColumn().getId());
        siblings.remove(task);
        Positions.renumber(siblings);
        tasks.delete(task);
    }

    private Task find(Long taskId) {
        return tasks.findById(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
    }

    private BoardColumn findColumn(Long columnId) {
        return columns.findById(columnId).orElseThrow(() -> new NotFoundException("Column", columnId));
    }

    private void lockBoard(Long boardId) {
        boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }

    private Long lockBoardOf(Long taskId, Long userId) {
        Long boardId = tasks.findBoardId(taskId).orElseThrow(() -> new NotFoundException("Task", taskId));
        lockBoard(boardId);
        access.requireMember(boardId, userId, "Task", taskId);
        return boardId;
    }
}
