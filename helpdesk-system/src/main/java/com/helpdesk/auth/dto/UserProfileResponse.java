package com.helpdesk.auth.dto;

import com.helpdesk.user.Role;
import com.helpdesk.user.User;

import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        String department,
        boolean active,
        Instant createdAt
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getDepartment(),
                user.isActive(),
                user.getCreatedAt()
        );
    }
}
