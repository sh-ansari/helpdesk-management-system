package com.helpdesk.user.dto;

import com.helpdesk.user.User;

public record AgentSummaryResponse(
        Long id,
        String fullName,
        String email,
        String department
) {
    public static AgentSummaryResponse from(User user) {
        return new AgentSummaryResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getDepartment()
        );
    }
}
