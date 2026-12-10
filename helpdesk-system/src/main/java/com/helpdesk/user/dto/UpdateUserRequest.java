package com.helpdesk.user.dto;

import com.helpdesk.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @NotNull(message = "Role is required")
        Role role,

        @Size(max = 100, message = "Department must not exceed 100 characters")
        String department
) {
}
