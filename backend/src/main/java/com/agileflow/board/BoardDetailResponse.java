package com.agileflow.board;

import com.agileflow.column.BoardColumn;
import com.agileflow.task.TaskResponse;
import java.util.List;

/** A whole board, ready to render: columns in order, each with its tasks in order. */
public record BoardDetailResponse(Long id, String name, String description, List<ColumnWithTasks> columns) {

    public record ColumnWithTasks(Long id, String name, int position, List<TaskResponse> tasks) {

        static ColumnWithTasks from(BoardColumn column, List<TaskResponse> tasks) {
            return new ColumnWithTasks(column.getId(), column.getName(), column.getPosition(), tasks);
        }
    }
}
