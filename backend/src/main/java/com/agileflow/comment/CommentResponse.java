package com.agileflow.comment;

import java.time.Instant;

public record CommentResponse(Long id, Long taskId, Long authorId, String authorName, String body,
        Instant createdAt) {

    static CommentResponse from(Comment comment) {
        return new CommentResponse(comment.getId(), comment.getTask().getId(), comment.getAuthor().getId(),
                comment.getAuthor().getName(), comment.getBody(), comment.getCreatedAt());
    }
}
