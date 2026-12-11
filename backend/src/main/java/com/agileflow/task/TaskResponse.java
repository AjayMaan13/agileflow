package com.agileflow.task;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(Long id, Long columnId, String title, String description, Priority priority,
        LocalDate dueDate, int position, Instant createdAt, Instant updatedAt) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(task.getId(), task.getBoardColumn().getId(), task.getTitle(), task.getDescription(),
                task.getPriority(), task.getDueDate(), task.getPosition(), task.getCreatedAt(), task.getUpdatedAt());
    }
}
