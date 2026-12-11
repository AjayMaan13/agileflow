package com.agileflow.member;

public record MemberResponse(Long userId, String email, String name, Role role) {

    static MemberResponse from(BoardMember member) {
        return new MemberResponse(member.getUser().getId(), member.getUser().getEmail(),
                member.getUser().getName(), member.getRole());
    }
}
