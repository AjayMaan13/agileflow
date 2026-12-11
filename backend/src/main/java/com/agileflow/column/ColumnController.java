package com.agileflow.column;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ColumnController {

    private final ColumnService service;

    public ColumnController(ColumnService service) {
        this.service = service;
    }

    @PostMapping("/boards/{boardId}/columns")
    @ResponseStatus(HttpStatus.CREATED)
    ColumnResponse create(@PathVariable Long boardId, @Valid @RequestBody ColumnRequest request) {
        return service.create(boardId, request);
    }

    @PutMapping("/columns/{columnId}")
    ColumnResponse rename(@PathVariable Long columnId, @Valid @RequestBody ColumnRequest request) {
        return service.rename(columnId, request);
    }

    @PutMapping("/columns/{columnId}/position")
    ColumnResponse move(@PathVariable Long columnId, @Valid @RequestBody MoveColumnRequest request) {
        return service.move(columnId, request);
    }

    @DeleteMapping("/columns/{columnId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long columnId) {
        service.delete(columnId);
    }
}
