package com.helpdesk.comment;

import com.helpdesk.comment.dto.CommentResponse;
import com.helpdesk.comment.dto.CreateCommentRequest;
import com.helpdesk.common.exception.BusinessRuleException;
import com.helpdesk.common.exception.ResourceNotFoundException;
import com.helpdesk.ticket.Ticket;
import com.helpdesk.ticket.TicketService;
import com.helpdesk.ticket.TicketStatus;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final TicketCommentRepository commentRepository;
    private final TicketService ticketService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long ticketId, String currentUserEmail) {
        User caller = findUserByEmail(currentUserEmail);
        ticketService.findAccessibleTicket(ticketId, caller);

        List<TicketComment> comments = (caller.getRole() == Role.EMPLOYEE)
                ? commentRepository.findAllByTicketIdAndInternalFalseOrderByCreatedAtAsc(ticketId)
                : commentRepository.findAllByTicketIdOrderByCreatedAtAsc(ticketId);

        return comments.stream()
                .map(CommentResponse::from)
                .toList();
    }

    @Transactional
    public CommentResponse addComment(Long ticketId, CreateCommentRequest request, String currentUserEmail) {
        User caller = findUserByEmail(currentUserEmail);
        if (!caller.isActive()) {
            throw new AccessDeniedException("Deactivated users cannot add comments");
        }

        Ticket ticket = ticketService.findAccessibleTicket(ticketId, caller);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new BusinessRuleException("Cannot add comments to a closed ticket");
        }

        boolean isInternal = Boolean.TRUE.equals(request.internal());
        if (isInternal && caller.getRole() == Role.EMPLOYEE) {
            throw new AccessDeniedException("Employees are not permitted to post internal comments");
        }

        TicketComment comment = new TicketComment();
        comment.setTicket(ticket);
        comment.setAuthor(caller);
        comment.setBody(request.body().trim());
        comment.setInternal(isInternal);

        return CommentResponse.from(commentRepository.save(comment));
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }
}
