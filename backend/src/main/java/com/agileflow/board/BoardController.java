package com.agileflow.board;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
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
@RequestMapping("/api/boards")
public class BoardController {

    private final BoardService service;

    public BoardController(BoardService service) {
        this.service = service;
    }

    @GetMapping
    List<BoardResponse> list() {
        return service.list();
    }

    @GetMapping("/{boardId}")
    BoardDetailResponse get(@PathVariable Long boardId) {
        return service.get(boardId);
    }

    @PostMapping
    ResponseEntity<BoardResponse> create(@Valid @RequestBody BoardRequest request) {
        BoardResponse board = service.create(request);
        return ResponseEntity.created(URI.create("/api/boards/" + board.id())).body(board);
    }

    @PutMapping("/{boardId}")
    BoardResponse update(@PathVariable Long boardId, @Valid @RequestBody BoardRequest request) {
        return service.update(boardId, request);
    }

    @DeleteMapping("/{boardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long boardId) {
        service.delete(boardId);
    }
}
