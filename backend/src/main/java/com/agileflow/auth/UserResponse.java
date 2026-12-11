package com.agileflow.auth;

import com.agileflow.user.User;

public record UserResponse(Long id, String email, String name) {

    static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getName());
    }
}
