package com.helpdesk.ticket.dto;

import com.helpdesk.user.Role;
import com.helpdesk.user.User;

public record UserSummaryDto(
        Long id,
        String fullName,
        String email,
        Role role
) {
    public static UserSummaryDto from(User user) {
        if (user == null) {
            return null;
        }
        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );
    }
}
