package com.helpdesk.dashboard;

import com.helpdesk.common.exception.ResourceNotFoundException;
import com.helpdesk.dashboard.dto.DashboardSummaryResponse;
import com.helpdesk.ticket.Ticket;
import com.helpdesk.ticket.TicketCategory;
import com.helpdesk.ticket.TicketPriority;
import com.helpdesk.ticket.TicketRepository;
import com.helpdesk.ticket.TicketStatus;
import com.helpdesk.ticket.dto.TicketResponse;
import com.helpdesk.user.Role;
import com.helpdesk.user.User;
import com.helpdesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final Set<TicketStatus> ACTIVE_STATUSES = EnumSet.of(
            TicketStatus.OPEN,
            TicketStatus.IN_PROGRESS
    );

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(String currentUserEmail) {
        User caller = userRepository.findByEmailIgnoreCase(currentUserEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", currentUserEmail));

        boolean isEmployee = caller.getRole() == Role.EMPLOYEE;

        List<Object[]> statusRows = isEmployee
                ? ticketRepository.countGroupedByStatusForCreator(caller.getId())
                : ticketRepository.countGroupedByStatus();
        List<Object[]> priorityRows = isEmployee
                ? ticketRepository.countGroupedByPriorityForCreator(caller.getId())
                : ticketRepository.countGroupedByPriority();
        List<Object[]> categoryRows = isEmployee
                ? ticketRepository.countGroupedByCategoryForCreator(caller.getId())
                : ticketRepository.countGroupedByCategory();

        Map<TicketStatus, Long> statusCounts = toEnumCounts(TicketStatus.class, statusRows);
        Map<TicketPriority, Long> priorityCounts = toEnumCounts(TicketPriority.class, priorityRows);
        Map<TicketCategory, Long> categoryCounts = toEnumCounts(TicketCategory.class, categoryRows);

        long openTickets = statusCounts.get(TicketStatus.OPEN);
        long inProgressTickets = statusCounts.get(TicketStatus.IN_PROGRESS);
        long resolvedTickets = statusCounts.get(TicketStatus.RESOLVED);
        long closedTickets = statusCounts.get(TicketStatus.CLOSED);
        long totalTickets = openTickets + inProgressTickets + resolvedTickets + closedTickets;

        long unassignedTickets = isEmployee
                ? ticketRepository.countByCreatedByIdAndAssignedToIsNullAndStatusIn(caller.getId(), ACTIVE_STATUSES)
                : ticketRepository.countByAssignedToIsNullAndStatusIn(ACTIVE_STATUSES);

        long myAssignedActiveTickets = isEmployee
                ? 0L
                : ticketRepository.countByAssignedToIdAndStatusIn(caller.getId(), ACTIVE_STATUSES);

        List<Ticket> recent = isEmployee
                ? ticketRepository.findTop5ByCreatedByIdOrderByCreatedAtDesc(caller.getId())
                : ticketRepository.findTop5ByOrderByCreatedAtDesc();

        List<TicketResponse> recentTickets = recent.stream()
                .map(TicketResponse::from)
                .toList();

        return new DashboardSummaryResponse(
                totalTickets,
                openTickets,
                inProgressTickets,
                resolvedTickets,
                closedTickets,
                unassignedTickets,
                myAssignedActiveTickets,
                priorityCounts,
                categoryCounts,
                recentTickets
        );
    }

    private <E extends Enum<E>> Map<E, Long> toEnumCounts(Class<E> enumClass, List<Object[]> rows) {
        Map<E, Long> counts = new EnumMap<>(enumClass);
        for (E value : enumClass.getEnumConstants()) {
            counts.put(value, 0L);
        }
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                counts.put(enumClass.cast(row[0]), ((Number) row[1]).longValue());
            }
        }
        return counts;
    }
}
