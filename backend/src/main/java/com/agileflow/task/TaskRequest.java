package com.agileflow.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Priority defaults to MEDIUM when left out. */
public record TaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        Priority priority,
        LocalDate dueDate) {
}
