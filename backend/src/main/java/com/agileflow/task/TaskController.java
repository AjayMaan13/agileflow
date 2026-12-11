package com.agileflow.task;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping("/tasks/{taskId}")
    TaskResponse get(@PathVariable Long taskId) {
        return service.get(taskId);
    }

    @PostMapping("/columns/{columnId}/tasks")
    ResponseEntity<TaskResponse> create(@PathVariable Long columnId, @Valid @RequestBody TaskRequest request) {
        TaskResponse task = service.create(columnId, request);
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @PutMapping("/tasks/{taskId}")
    TaskResponse update(@PathVariable Long taskId, @Valid @RequestBody TaskRequest request) {
        return service.update(taskId, request);
    }

    @PutMapping("/tasks/{taskId}/position")
    TaskResponse move(@PathVariable Long taskId, @Valid @RequestBody MoveTaskRequest request) {
        return service.move(taskId, request);
    }

    @DeleteMapping("/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long taskId) {
        service.delete(taskId);
    }
}
