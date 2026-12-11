package com.agileflow.member;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.agileflow.common.ForbiddenException;
import com.agileflow.common.NotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BoardAccessTest {

    @Mock
    private BoardMemberRepository members;
    @InjectMocks
    private BoardAccess access;

    @Test
    void outsiderIsToldTheResourceDoesNotExist() {
        when(members.existsByBoardIdAndUserId(1L, 7L)).thenReturn(false);

        assertThatThrownBy(() -> access.requireMember(1L, 7L, "Task", 5L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Task 5 not found");
    }

    @Test
    void memberPassesTheMembershipCheck() {
        when(members.existsByBoardIdAndUserId(1L, 7L)).thenReturn(true);

        assertThatCode(() -> access.requireMember(1L, 7L)).doesNotThrowAnyException();
    }

    @Test
    void memberIsNotAnOwner() {
        givenRole(Role.MEMBER);

        assertThatThrownBy(() -> access.requireOwner(1L, 7L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void ownerPassesTheOwnerCheck() {
        givenRole(Role.OWNER);

        assertThatCode(() -> access.requireOwner(1L, 7L)).doesNotThrowAnyException();
    }

    private void givenRole(Role role) {
        when(members.findRole(1L, 7L)).thenReturn(Optional.of(role));
    }
}
