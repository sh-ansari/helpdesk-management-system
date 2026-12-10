package com.helpdesk.comment.dto;

import com.helpdesk.comment.TicketComment;
import com.helpdesk.ticket.dto.UserSummaryDto;

import java.time.Instant;

public record CommentResponse(
        Long id,
        Long ticketId,
        UserSummaryDto author,
        String body,
        boolean internal,
        Instant createdAt,
        Instant updatedAt
) {
    public static CommentResponse from(TicketComment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getTicket().getId(),
                UserSummaryDto.from(comment.getAuthor()),
                comment.getBody(),
                comment.isInternal(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }
}
