package com.helpdesk.dashboard.dto;

import com.helpdesk.ticket.TicketCategory;
import com.helpdesk.ticket.TicketPriority;
import com.helpdesk.ticket.dto.TicketResponse;

import java.util.List;
import java.util.Map;

public record DashboardSummaryResponse(
        long totalTickets,
        long openTickets,
        long inProgressTickets,
        long resolvedTickets,
        long closedTickets,
        long unassignedTickets,
        long myAssignedActiveTickets,
        Map<TicketPriority, Long> ticketsByPriority,
        Map<TicketCategory, Long> ticketsByCategory,
        List<TicketResponse> recentTickets
) {
}
