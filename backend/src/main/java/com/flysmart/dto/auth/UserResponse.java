package com.flysmart.dto.auth;

import com.flysmart.entity.Role;
import com.flysmart.entity.User;

import java.time.Instant;

/**
 * Public user profile representation (excludes passwordHash).
 */
public record UserResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
