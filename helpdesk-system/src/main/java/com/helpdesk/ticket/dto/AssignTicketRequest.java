package com.helpdesk.ticket.dto;

import jakarta.validation.constraints.NotNull;

public record AssignTicketRequest(
        @NotNull(message = "Assignee user ID is required")
        Long assigneeId
) {
}
