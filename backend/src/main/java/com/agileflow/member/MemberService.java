package com.agileflow.member;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
import com.agileflow.common.ConflictException;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.NotFoundException;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MemberService {

    private final BoardRepository boards;
    private final BoardMemberRepository members;
    private final UserRepository users;
    private final BoardAccess access;

    public MemberService(BoardRepository boards, BoardMemberRepository members, UserRepository users,
            BoardAccess access) {
        this.boards = boards;
        this.members = members;
        this.users = users;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> list(Long boardId, Long userId) {
        access.requireMember(boardId, userId);
        return members.findByBoardIdWithUsers(boardId).stream().map(MemberResponse::from).toList();
    }

    public MemberResponse add(Long boardId, Long userId, MemberRequest request) {
        Board board = lock(boardId);
        access.requireOwner(boardId, userId);
        User user = users.findByEmail(User.normalizeEmail(request.email()))
                .orElseThrow(() -> new NotFoundException("No user is registered with that email"));
        if (members.existsByBoardIdAndUserId(boardId, user.getId())) {
            throw new ConflictException("That user is already on the board");
        }
        return MemberResponse.from(members.save(new BoardMember(board, user, Role.MEMBER)));
    }

    /** The owner can remove anyone else; members can only remove themselves. */
    public void remove(Long boardId, Long userId, Long memberUserId) {
        lock(boardId);
        if (userId.equals(memberUserId)) {
            access.requireMember(boardId, userId);
        } else {
            access.requireOwner(boardId, userId);
        }
        BoardMember member = members.findByBoardIdAndUserId(boardId, memberUserId)
                .orElseThrow(() -> new NotFoundException("Member", memberUserId));
        if (member.getRole() == Role.OWNER) {
            throw new InvalidRequestException("The owner cannot leave the board");
        }
        members.delete(member);
    }

    private Board lock(Long boardId) {
        return boards.findByIdForUpdate(boardId).orElseThrow(() -> new NotFoundException("Board", boardId));
    }
}
