package com.agileflow.member;

import com.agileflow.auth.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/boards/{boardId}/members")
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping
    List<MemberResponse> list(@PathVariable Long boardId, @AuthenticationPrincipal Jwt jwt) {
        return service.list(boardId, CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    MemberResponse add(@PathVariable Long boardId, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MemberRequest request) {
        return service.add(boardId, CurrentUser.id(jwt), request);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable Long boardId, @PathVariable Long userId, @AuthenticationPrincipal Jwt jwt) {
        service.remove(boardId, CurrentUser.id(jwt), userId);
    }
}
