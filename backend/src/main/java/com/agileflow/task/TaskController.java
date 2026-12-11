package com.agileflow.task;

import com.agileflow.auth.CurrentUser;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
    TaskResponse get(@PathVariable Long taskId, @AuthenticationPrincipal Jwt jwt) {
        return service.get(taskId, CurrentUser.id(jwt));
    }

    @PostMapping("/columns/{columnId}/tasks")
    ResponseEntity<TaskResponse> create(@PathVariable Long columnId, @Valid @RequestBody TaskRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        TaskResponse task = service.create(columnId, request, CurrentUser.id(jwt));
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @PutMapping("/tasks/{taskId}")
    TaskResponse update(@PathVariable Long taskId, @Valid @RequestBody TaskRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.update(taskId, request, CurrentUser.id(jwt));
    }

    @PutMapping("/tasks/{taskId}/position")
    TaskResponse move(@PathVariable Long taskId, @Valid @RequestBody MoveTaskRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.move(taskId, request, CurrentUser.id(jwt));
    }

    @DeleteMapping("/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long taskId, @AuthenticationPrincipal Jwt jwt) {
        service.delete(taskId, CurrentUser.id(jwt));
    }
}
