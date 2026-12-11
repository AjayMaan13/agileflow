package com.agileflow.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.agileflow.board.Board;
import com.agileflow.board.BoardRepository;
import com.agileflow.common.ConflictException;
import com.agileflow.common.InvalidRequestException;
import com.agileflow.common.NotFoundException;
import com.agileflow.user.User;
import com.agileflow.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final Long OWNER = 1L;
    private static final Long OTHER = 2L;

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardMemberRepository members;
    @Mock
    private UserRepository users;
    @Mock
    private BoardAccess access;
    @InjectMocks
    private MemberService service;

    private Board board;
    private User other;

    @BeforeEach
    void setUp() {
        board = new Board("Board", null);
        other = new User("bob@example.com", "Bob", "hash");
        ReflectionTestUtils.setField(other, "id", OTHER);
        lenient().when(boards.findByIdForUpdate(10L)).thenReturn(Optional.of(board));
    }

    @Test
    void addCreatesARegularMember() {
        when(users.findByEmail("bob@example.com")).thenReturn(Optional.of(other));
        when(members.save(any(BoardMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MemberResponse response = service.add(10L, OWNER, new MemberRequest("Bob@Example.com"));

        assertThat(response.role()).isEqualTo(Role.MEMBER);
        assertThat(response.userId()).isEqualTo(OTHER);
    }

    @Test
    void addRejectsSomeoneAlreadyOnTheBoard() {
        when(users.findByEmail("bob@example.com")).thenReturn(Optional.of(other));
        when(members.existsByBoardIdAndUserId(10L, OTHER)).thenReturn(true);

        assertThatThrownBy(() -> service.add(10L, OWNER, new MemberRequest("bob@example.com")))
                .isInstanceOf(ConflictException.class);
        verify(members, never()).save(any());
    }

    @Test
    void addRejectsAnUnregisteredEmail() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(10L, OWNER, new MemberRequest("nobody@example.com")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void removingSomeoneElseNeedsTheOwner() {
        BoardMember member = new BoardMember(board, other, Role.MEMBER);
        when(members.findByBoardIdAndUserId(10L, OTHER)).thenReturn(Optional.of(member));

        service.remove(10L, OWNER, OTHER);

        verify(access).requireOwner(10L, OWNER);
        verify(members).delete(member);
    }

    @Test
    void leavingOnlyNeedsMembership() {
        BoardMember member = new BoardMember(board, other, Role.MEMBER);
        when(members.findByBoardIdAndUserId(10L, OTHER)).thenReturn(Optional.of(member));

        service.remove(10L, OTHER, OTHER);

        verify(access).requireMember(10L, OTHER);
        verify(access, never()).requireOwner(any(), any());
        verify(members).delete(member);
    }

    @Test
    void theOwnerCannotBeRemoved() {
        when(members.findByBoardIdAndUserId(10L, OWNER))
                .thenReturn(Optional.of(new BoardMember(board, other, Role.OWNER)));

        assertThatThrownBy(() -> service.remove(10L, OWNER, OWNER)).isInstanceOf(InvalidRequestException.class);
        verify(members, never()).delete(any(BoardMember.class));
    }

    @Test
    void listShowsTheMembersToAMember() {
        when(members.findByBoardIdWithUsers(10L))
                .thenReturn(java.util.List.of(new BoardMember(board, other, Role.MEMBER)));

        assertThat(service.list(10L, OWNER)).extracting(MemberResponse::email).containsExactly("bob@example.com");
        verify(access).requireMember(10L, OWNER);
    }

    @Test
    void removingSomeoneNotOnTheBoardFails() {
        when(members.findByBoardIdAndUserId(10L, OTHER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(10L, OWNER, OTHER)).isInstanceOf(NotFoundException.class);
        verify(members, never()).delete(any(BoardMember.class));
    }
}
