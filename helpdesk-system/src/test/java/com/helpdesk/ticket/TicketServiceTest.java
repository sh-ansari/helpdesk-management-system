package com.helpdesk.ticket;

import com.helpdesk.common.dto.PageResponse;
import com.helpdesk.common.exception.BusinessRuleException;
import com.helpdesk.common.exception.InvalidTicketTransitionException;
import com.helpdesk.common.exception.ResourceNotFoundException;
import com.helpdesk.ticket.dto.AssignTicketRequest;
import com.helpdesk.ticket.dto.CreateTicketRequest;
import com.helpdesk.ticket.dto.TicketResponse;
import com.helpdesk.ticket.dto.UpdateTicketRequest;
import com.helpdesk.ticket.dto.UpdateTicketStatusRequest;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketService ticketService;

    @Test
    @SuppressWarnings("unchecked")
    void getTickets_shouldReturnPagedTicketsForEmployee() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.OPEN, employee, null);
        Page<Ticket> page = new PageImpl<>(List.of(ticket));

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(employee));
        when(ticketRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<TicketResponse> response = ticketService.getTickets(
                null, null, null, null, null, 999L, null, 0, 10, "createdAt", "desc", "emp@helpdesk.com"
        );

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).ticketNumber()).isEqualTo("HD-00001");
    }

    @Test
    void getTickets_shouldThrowWhenSortFieldIsInvalid() {
        assertThatThrownBy(() -> ticketService.getTickets(
                null, null, null, null, null, null, null, 0, 10, "resolutionNotes", "desc", "emp@helpdesk.com"
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid sort field");
    }

    @Test
    void getTicketById_shouldDenyEmployeeViewingAnotherEmployeesTicket() {
        User owner = createUser(10L, "owner@helpdesk.com", Role.EMPLOYEE, true);
        User otherEmployee = createUser(11L, "other@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.OPEN, owner, null);

        when(userRepository.findByEmailIgnoreCase("other@helpdesk.com")).thenReturn(Optional.of(otherEmployee));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.getTicketById(1L, "other@helpdesk.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getTicketById_shouldAllowSupportAgentViewingAnyTicket() {
        User owner = createUser(10L, "owner@helpdesk.com", Role.EMPLOYEE, true);
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.OPEN, owner, null);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));

        TicketResponse response = ticketService.getTicketById(1L, "agent@helpdesk.com");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.ticketNumber()).isEqualTo("HD-00001");
    }

    @Test
    void createTicket_shouldAssignFormattedTicketNumberAndDefaultPriority() {
        User creator = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        CreateTicketRequest request = new CreateTicketRequest(
                "  VPN connection fails ",
                "  Unable to connect to corporate VPN from home network. ",
                null,
                TicketCategory.NETWORK
        );

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(creator));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(42L);
            }
            return t;
        });

        TicketResponse response = ticketService.createTicket(request, "emp@helpdesk.com");

        verify(ticketRepository, times(2)).save(any(Ticket.class));
        assertThat(response.ticketNumber()).isEqualTo("HD-00042");
        assertThat(response.title()).isEqualTo("VPN connection fails");
        assertThat(response.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(response.priority()).isEqualTo(TicketPriority.MEDIUM);
        assertThat(response.category()).isEqualTo(TicketCategory.NETWORK);
    }

    @Test
    void createTicket_shouldDenyDeactivatedUser() {
        User inactive = createUser(10L, "inactive@helpdesk.com", Role.EMPLOYEE, false);
        CreateTicketRequest request = new CreateTicketRequest(
                "Laptop issue", "My laptop screen flickers intermittently.", TicketPriority.HIGH, TicketCategory.HARDWARE
        );

        when(userRepository.findByEmailIgnoreCase("inactive@helpdesk.com")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> ticketService.createTicket(request, "inactive@helpdesk.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void updateTicket_shouldRejectEmployeeEditingNonOpenTicket() {
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.IN_PROGRESS, owner, null);
        UpdateTicketRequest request = new UpdateTicketRequest(
                "Updated Title", "Updated description with enough characters.", TicketPriority.HIGH, TicketCategory.SOFTWARE
        );

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(owner));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.updateTicket(1L, request, "emp@helpdesk.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("OPEN status");
    }

    @Test
    void updateTicket_shouldRejectClosedTicketForAnyRole() {
        User admin = createUser(1L, "admin@helpdesk.com", Role.ADMIN, true);
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.CLOSED, owner, null);
        UpdateTicketRequest request = new UpdateTicketRequest(
                "Updated Title", "Updated description with enough characters.", TicketPriority.HIGH, TicketCategory.SOFTWARE
        );

        when(userRepository.findByEmailIgnoreCase("admin@helpdesk.com")).thenReturn(Optional.of(admin));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.updateTicket(1L, request, "admin@helpdesk.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Closed tickets");
    }

    @Test
    void assignTicket_shouldAssignActiveAgentAndMoveOpenToInProgress() {
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.OPEN, owner, null);

        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(20L)).thenReturn(Optional.of(agent));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketResponse response = ticketService.assignTicket(1L, new AssignTicketRequest(20L));

        assertThat(response.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(response.assignedTo().id()).isEqualTo(20L);
    }

    @Test
    void assignTicket_shouldRejectEmployeeOrInactiveOrResolvedTicket() {
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        User inactiveAgent = createUser(21L, "inactive.agent@helpdesk.com", Role.SUPPORT_AGENT, false);
        Ticket openTicket = createTicket(1L, "HD-00001", TicketStatus.OPEN, owner, null);
        Ticket resolvedTicket = createTicket(2L, "HD-00002", TicketStatus.RESOLVED, owner, null);

        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(openTicket));
        when(userRepository.findById(10L)).thenReturn(Optional.of(owner));
        when(userRepository.findById(21L)).thenReturn(Optional.of(inactiveAgent));
        when(ticketRepository.findWithUsersById(2L)).thenReturn(Optional.of(resolvedTicket));

        assertThatThrownBy(() -> ticketService.assignTicket(1L, new AssignTicketRequest(10L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("SUPPORT_AGENT or ADMIN");

        assertThatThrownBy(() -> ticketService.assignTicket(1L, new AssignTicketRequest(21L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("deactivated");

        assertThatThrownBy(() -> ticketService.assignTicket(2L, new AssignTicketRequest(10L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("RESOLVED");
    }

    @Test
    void updateStatus_shouldApplySideEffectsForResolveReopenUnassignAndClose() {
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        Ticket ticket = createTicket(1L, "HD-00001", TicketStatus.IN_PROGRESS, owner, agent);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(owner));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketResponse resolved = ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.RESOLVED, " Reset VPN profile "), "agent@helpdesk.com"
        );
        assertThat(resolved.status()).isEqualTo(TicketStatus.RESOLVED);
        assertThat(resolved.resolutionNotes()).isEqualTo("Reset VPN profile");
        assertThat(resolved.resolvedAt()).isNotNull();

        TicketResponse reopened = ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.IN_PROGRESS, null), "emp@helpdesk.com"
        );
        assertThat(reopened.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(reopened.resolvedAt()).isNull();

        TicketResponse returnedToQueue = ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.OPEN, null), "agent@helpdesk.com"
        );
        assertThat(returnedToQueue.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(returnedToQueue.assignedTo()).isNull();

        TicketResponse closed = ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.CLOSED, null), "emp@helpdesk.com"
        );
        assertThat(closed.status()).isEqualTo(TicketStatus.CLOSED);
        assertThat(closed.closedAt()).isNotNull();
    }

    @Test
    void updateStatus_shouldRejectInvalidTransitionsAndDisallowedEmployeeTransitions() {
        User owner = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE, true);
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT, true);
        Ticket openTicket = createTicket(1L, "HD-00001", TicketStatus.OPEN, owner, null);

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(owner));
        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(ticketRepository.findWithUsersById(1L)).thenReturn(Optional.of(openTicket));

        assertThatThrownBy(() -> ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.OPEN, null), "agent@helpdesk.com"
        ))
                .isInstanceOf(InvalidTicketTransitionException.class)
                .hasMessageContaining("already in status");

        assertThatThrownBy(() -> ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.RESOLVED, null), "agent@helpdesk.com"
        ))
                .isInstanceOf(InvalidTicketTransitionException.class)
                .hasMessageContaining("OPEN to RESOLVED");

        assertThatThrownBy(() -> ticketService.updateStatus(
                1L, new UpdateTicketStatusRequest(TicketStatus.IN_PROGRESS, null), "emp@helpdesk.com"
        ))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getTicketById_shouldThrowWhenTicketMissing() {
        User admin = createUser(1L, "admin@helpdesk.com", Role.ADMIN, true);
        when(userRepository.findByEmailIgnoreCase("admin@helpdesk.com")).thenReturn(Optional.of(admin));
        when(ticketRepository.findWithUsersById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.getTicketById(999L, "admin@helpdesk.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private User createUser(Long id, String email, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setDepartment("IT");
        user.setActive(active);
        return user;
    }

    private Ticket createTicket(Long id, String ticketNumber, TicketStatus status, User createdBy, User assignedTo) {
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setTicketNumber(ticketNumber);
        ticket.setTitle("Sample ticket");
        ticket.setDescription("Sample ticket detailed description");
        ticket.setStatus(status);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setCategory(TicketCategory.SOFTWARE);
        ticket.setCreatedBy(createdBy);
        ticket.setAssignedTo(assignedTo);
        ticket.setCreatedAt(Instant.now());
        ticket.setUpdatedAt(Instant.now());
        return ticket;
    }
}
