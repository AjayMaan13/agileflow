package com.agileflow.member;

import com.agileflow.common.ForbiddenException;
import com.agileflow.common.NotFoundException;
import org.springframework.stereotype.Component;

/**
 * The one place that decides who may touch a board. People outside a board get
 * "not found" rather than "forbidden", so they cannot probe which ids exist.
 */
@Component
public class BoardAccess {

    private final BoardMemberRepository members;

    public BoardAccess(BoardMemberRepository members) {
        this.members = members;
    }

    /**
     * @param resource   what the caller asked for ("Board", "Task", ...), used in the error
     * @param resourceId its id
     */
    public void requireMember(Long boardId, Long userId, String resource, Long resourceId) {
        if (!members.existsByBoardIdAndUserId(boardId, userId)) {
            throw new NotFoundException(resource, resourceId);
        }
    }

    public void requireMember(Long boardId, Long userId) {
        requireMember(boardId, userId, "Board", boardId);
    }

    public void requireOwner(Long boardId, Long userId) {
        Role role = members.findRole(boardId, userId)
                .orElseThrow(() -> new NotFoundException("Board", boardId));
        if (role != Role.OWNER) {
            throw new ForbiddenException("Only the board owner can do that");
        }
    }
}
