package com.agileflow.board;

import com.agileflow.auth.CurrentUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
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
@RequestMapping("/api/boards")
public class BoardController {

    private final BoardService service;

    public BoardController(BoardService service) {
        this.service = service;
    }

    @GetMapping
    List<BoardResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt));
    }

    @GetMapping("/{boardId}")
    BoardDetailResponse get(@PathVariable Long boardId, @AuthenticationPrincipal Jwt jwt) {
        return service.get(boardId, CurrentUser.id(jwt));
    }

    @PostMapping
    ResponseEntity<BoardResponse> create(@Valid @RequestBody BoardRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        BoardResponse board = service.create(request, CurrentUser.id(jwt));
        return ResponseEntity.created(URI.create("/api/boards/" + board.id())).body(board);
    }

    @PutMapping("/{boardId}")
    BoardResponse update(@PathVariable Long boardId, @Valid @RequestBody BoardRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.update(boardId, request, CurrentUser.id(jwt));
    }

    @DeleteMapping("/{boardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long boardId, @AuthenticationPrincipal Jwt jwt) {
        service.delete(boardId, CurrentUser.id(jwt));
    }
}
