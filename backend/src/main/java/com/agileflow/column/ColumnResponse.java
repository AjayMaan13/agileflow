package com.agileflow.column;

public record ColumnResponse(Long id, Long boardId, String name, int position) {

    static ColumnResponse from(BoardColumn column) {
        return new ColumnResponse(column.getId(), column.getBoard().getId(), column.getName(), column.getPosition());
    }
}
