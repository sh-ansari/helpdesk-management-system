package com.helpdesk.dashboard;

import com.helpdesk.dashboard.dto.DashboardSummaryResponse;
import com.helpdesk.ticket.Ticket;
import com.helpdesk.ticket.TicketCategory;
import com.helpdesk.ticket.TicketPriority;
import com.helpdesk.ticket.TicketRepository;
import com.helpdesk.ticket.TicketStatus;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void getSummary_shouldReturnGlobalMetricsForSupportAgent() {
        User agent = createUser(20L, "agent@helpdesk.com", Role.SUPPORT_AGENT);
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE);
        Ticket recent = createTicket(1L, "HD-00001", employee, agent);

        when(userRepository.findByEmailIgnoreCase("agent@helpdesk.com")).thenReturn(Optional.of(agent));
        when(ticketRepository.countGroupedByStatus()).thenReturn(List.of(
                new Object[]{TicketStatus.OPEN, 3L},
                new Object[]{TicketStatus.IN_PROGRESS, 2L},
                new Object[]{TicketStatus.RESOLVED, 1L}
        ));
        when(ticketRepository.countGroupedByPriority()).thenReturn(List.<Object[]>of(
                new Object[]{TicketPriority.HIGH, 4L},
                new Object[]{TicketPriority.LOW, 2L}
        ));
        when(ticketRepository.countGroupedByCategory()).thenReturn(List.<Object[]>of(
                new Object[]{TicketCategory.NETWORK, 5L},
                new Object[]{TicketCategory.HARDWARE, 1L}
        ));
        when(ticketRepository.countByAssignedToIsNullAndStatusIn(anyCollection())).thenReturn(2L);
        when(ticketRepository.countByAssignedToIdAndStatusIn(eq(20L), anyCollection())).thenReturn(3L);
        when(ticketRepository.findTop5ByOrderByCreatedAtDesc()).thenReturn(List.of(recent));

        DashboardSummaryResponse summary = dashboardService.getSummary("agent@helpdesk.com");

        assertThat(summary.totalTickets()).isEqualTo(6L);
        assertThat(summary.openTickets()).isEqualTo(3L);
        assertThat(summary.inProgressTickets()).isEqualTo(2L);
        assertThat(summary.resolvedTickets()).isEqualTo(1L);
        assertThat(summary.closedTickets()).isEqualTo(0L);
        assertThat(summary.unassignedTickets()).isEqualTo(2L);
        assertThat(summary.myAssignedActiveTickets()).isEqualTo(3L);
        assertThat(summary.ticketsByPriority().get(TicketPriority.HIGH)).isEqualTo(4L);
        assertThat(summary.ticketsByPriority().get(TicketPriority.URGENT)).isEqualTo(0L);
        assertThat(summary.ticketsByCategory().get(TicketCategory.NETWORK)).isEqualTo(5L);
        assertThat(summary.recentTickets()).hasSize(1);
    }

    @Test
    void getSummary_shouldScopeMetricsToCreatorForEmployee() {
        User employee = createUser(10L, "emp@helpdesk.com", Role.EMPLOYEE);
        Ticket ownTicket = createTicket(2L, "HD-00002", employee, null);

        when(userRepository.findByEmailIgnoreCase("emp@helpdesk.com")).thenReturn(Optional.of(employee));
        when(ticketRepository.countGroupedByStatusForCreator(10L)).thenReturn(List.<Object[]>of(
                new Object[]{TicketStatus.OPEN, 1L}
        ));
        when(ticketRepository.countGroupedByPriorityForCreator(10L)).thenReturn(List.<Object[]>of(
                new Object[]{TicketPriority.MEDIUM, 1L}
        ));
        when(ticketRepository.countGroupedByCategoryForCreator(10L)).thenReturn(List.<Object[]>of(
                new Object[]{TicketCategory.ACCESS, 1L}
        ));
        when(ticketRepository.countByCreatedByIdAndAssignedToIsNullAndStatusIn(eq(10L), anyCollection()))
                .thenReturn(1L);
        when(ticketRepository.findTop5ByCreatedByIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(ownTicket));

        DashboardSummaryResponse summary = dashboardService.getSummary("emp@helpdesk.com");

        assertThat(summary.totalTickets()).isEqualTo(1L);
        assertThat(summary.openTickets()).isEqualTo(1L);
        assertThat(summary.unassignedTickets()).isEqualTo(1L);
        assertThat(summary.myAssignedActiveTickets()).isEqualTo(0L);
        assertThat(summary.recentTickets()).hasSize(1);
        verify(ticketRepository).countGroupedByStatusForCreator(10L);
    }

    private User createUser(Long id, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hashed");
        user.setRole(role);
        user.setActive(true);
        return user;
    }

    private Ticket createTicket(Long id, String ticketNumber, User creator, User assignee) {
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setTicketNumber(ticketNumber);
        ticket.setTitle("Sample");
        ticket.setDescription("Sample description text");
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setPriority(TicketPriority.MEDIUM);
        ticket.setCategory(TicketCategory.SOFTWARE);
        ticket.setCreatedBy(creator);
        ticket.setAssignedTo(assignee);
        ticket.setCreatedAt(Instant.now());
        ticket.setUpdatedAt(Instant.now());
        return ticket;
    }
}
