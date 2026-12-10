package com.helpdesk.comment;

import com.helpdesk.comment.dto.CommentResponse;
import com.helpdesk.comment.dto.CreateCommentRequest;
import com.helpdesk.common.exception.BusinessRuleException;
import com.helpdesk.ticket.Ticket;
import com.helpdesk.ticket.TicketCategory;
import com.helpdesk.ticket.TicketPriority;
import com.helpdesk.ticket.TicketService;
import com.helpdesk.ticket.TicketStatus;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private TicketCommentRepository commentRepository;
    @Mock
    private TicketService ticketService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CommentService commentService;

    @Test
    void getComments_shouldExcludeInternalNotesForEmployee() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, TicketStatus.OPEN, employee);
        TicketComment publicComment = createComment(100L, ticket, employee, "Public update", false);

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(employee));
        when(ticketService.findAccessibleTicket(1L, employee)).thenReturn(ticket);
        when(commentRepository.findAllByTicketIdAndInternalFalseOrderByCreatedAtAsc(1L))
                .thenReturn(List.of(publicComment));

        List<CommentResponse> result = commentService.getComments(1L, "emp@helpdesk.com");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).internal()).isFalse();
        verify(commentRepository).findAllByTicketIdAndInternalFalseOrderByCreatedAtAsc(1L);
    }

    @Test
    void getComments_shouldIncludeInternalNotesForSupportAgent() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        Ticket ticket = createTicket(1L, TicketStatus.IN_PROGRESS, employee);
        TicketComment internalNote = createComment(101L, ticket, agent, "Internal triage note", true);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(ticketService.findAccessibleTicket(1L, agent)).thenReturn(ticket);
        when(commentRepository.findAllByTicketIdOrderByCreatedAtAsc(1L))
                .thenReturn(List.of(internalNote));

        List<CommentResponse> result = commentService.getComments(1L, "agent@helpdesk.com");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).internal()).isTrue();
        verify(commentRepository).findAllByTicketIdOrderByCreatedAtAsc(1L);
    }

    @Test
    void addComment_shouldPersistTrimmedCommentAndDefaultInternalFalse() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, TicketStatus.OPEN, employee);

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(employee));
        when(ticketService.findAccessibleTicket(1L, employee)).thenReturn(ticket);
        when(commentRepository.save(any(TicketComment.class))).thenAnswer(inv -> {
            TicketComment saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        CommentResponse response = commentService.addComment(
                1L, new CreateCommentRequest("  Attached screenshot of error  ", null), "emp@helpdesk.com"
        );

        ArgumentCaptor<TicketComment> captor = ArgumentCaptor.forClass(TicketComment.class);
        verify(commentRepository).save(captor.capture());
        assertThat(captor.getValue().getBody()).isEqualTo("Attached screenshot of error");
        assertThat(captor.getValue().isInternal()).isFalse();
        assertThat(response.id()).isEqualTo(55L);
    }

    @Test
    void addComment_shouldRejectInternalCommentFromEmployee() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, TicketStatus.OPEN, employee);

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(employee));
        when(ticketService.findAccessibleTicket(1L, employee)).thenReturn(ticket);

        assertThatThrownBy(() -> commentService.addComment(
                1L, new CreateCommentRequest("Trying internal note", true), "emp@helpdesk.com"
        ))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("internal comments");
    }

    @Test
    void addComment_shouldRejectCommentingOnClosedTicket() {
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket closedTicket = createTicket(1L, TicketStatus.CLOSED, employee);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(ticketService.findAccessibleTicket(1L, agent)).thenReturn(closedTicket);

        assertThatThrownBy(() -> commentService.addComment(
                1L, new CreateCommentRequest("Follow-up note", false), "agent@helpdesk.com"
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("closed ticket");
    }

    @Test
    void addComment_shouldRejectDeactivatedUser() {
        User inactive = createUser(10L, "inactive@helpdesk.com", Role.EMPLOYEE, false);
        when(userRepository.findByEmailIgnoreCase("inactive@helpdesk.com")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> commentService.addComment(
                1L, new CreateCommentRequest("Hello", false), "inactive@helpdesk.com"
        ))
                .isInstanceOf(AccessDeniedException.class);
    }

    private User createUser(Long id, String email, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setActive(active);
        return user;
    }

    private Ticket createTicket(Long id, TicketStatus status, User creator) {
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setTicketNumber("HD-00001");
        ticket.setTitle("Test Ticket");
        ticket.setDescription("Detailed description for test ticket");
        ticket.setStatus(status);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setCategory(TicketCategory.SOFTWARE);
        ticket.setCreatedBy(creator);
        return ticket;
    }

    private TicketComment createComment(Long id, Ticket ticket, User author, String body, boolean internal) {
        TicketComment comment = new TicketComment();
        comment.setId(id);
        comment.setTicket(ticket);
        comment.setAuthor(author);
        comment.setBody(body);
        comment.setInternal(internal);
        comment.setCreatedAt(Instant.now());
        comment.setUpdatedAt(Instant.now());
        return comment;
    }
}
