package com.agileflow.board;

import java.time.Instant;

public record BoardResponse(Long id, String name, String description, Instant createdAt, Instant updatedAt) {

    static BoardResponse from(Board board) {
        return new BoardResponse(board.getId(), board.getName(), board.getDescription(),
                board.getCreatedAt(), board.getUpdatedAt());
    }
}
