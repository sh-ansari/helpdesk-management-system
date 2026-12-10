package com.helpdesk.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
        @NotBlank(message = "Comment body is required")
        @Size(max = 3000, message = "Comment body must not exceed 3000 characters")
        String body,

        Boolean internal
) {
}
