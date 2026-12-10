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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "ticketNumber", "title", "status", "priority", "category", "createdAt", "updatedAt"
    );

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(TicketStatus.OPEN, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(TicketStatus.IN_PROGRESS, EnumSet.of(TicketStatus.RESOLVED, TicketStatus.OPEN));
        ALLOWED_TRANSITIONS.put(TicketStatus.RESOLVED, EnumSet.of(TicketStatus.CLOSED, TicketStatus.IN_PROGRESS));
        ALLOWED_TRANSITIONS.put(TicketStatus.CLOSED, EnumSet.noneOf(TicketStatus.class));
    }

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> getTickets(
            TicketStatus status,
            TicketPriority priority,
            TicketCategory category,
            Long assignedToId,
            Boolean unassignedOnly,
            Long createdById,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir,
            String currentUserEmail) {
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BusinessRuleException("Invalid sort field: '" + sortBy + "'");
        }

        User caller = findUserByEmail(currentUserEmail);
        Long effectiveCreatedById = (caller.getRole() == Role.EMPLOYEE) ? caller.getId() : createdById;

        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        Specification<Ticket> spec = TicketSpecification.withFilters(
                status, priority, category, assignedToId, unassignedOnly, effectiveCreatedById, search
        );

        Page<TicketResponse> result = ticketRepository.findAll(spec, pageable).map(TicketResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public TicketResponse getTicketById(Long ticketId, String currentUserEmail) {
        User caller = findUserByEmail(currentUserEmail);
        Ticket ticket = findAccessibleTicket(ticketId, caller);
        return TicketResponse.from(ticket);
    }

    @Transactional
    public TicketResponse createTicket(CreateTicketRequest request, String currentUserEmail) {
        User creator = findUserByEmail(currentUserEmail);
        if (!creator.isActive()) {
            throw new AccessDeniedException("Deactivated users cannot create tickets");
        }

        Ticket ticket = new Ticket();
        ticket.setTicketNumber("TMP-" + UUID.randomUUID().toString().substring(0, 12));
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setPriority(request.priority() != null ? request.priority() : TicketPriority.MEDIUM);
        ticket.setCategory(request.category());
        ticket.setCreatedBy(creator);

        Ticket saved = ticketRepository.save(ticket);
        saved.setTicketNumber(String.format("HD-%05d", saved.getId()));
        return TicketResponse.from(ticketRepository.save(saved));
    }

    @Transactional
    public TicketResponse updateTicket(Long ticketId, UpdateTicketRequest request, String currentUserEmail) {
        User caller = findUserByEmail(currentUserEmail);
        Ticket ticket = findAccessibleTicket(ticketId, caller);

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new BusinessRuleException("Closed tickets cannot be edited");
        }
        if (caller.getRole() == Role.EMPLOYEE && ticket.getStatus() != TicketStatus.OPEN) {
            throw new BusinessRuleException("Employees can only edit tickets while in OPEN status");
        }

        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setPriority(request.priority());
        ticket.setCategory(request.category());

        return TicketResponse.from(ticketRepository.save(ticket));
    }

    @Transactional
    public TicketResponse assignTicket(Long ticketId, AssignTicketRequest request) {
        Ticket ticket = findTicketOrThrow(ticketId);
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new BusinessRuleException("Cannot assign a ticket that is already " + ticket.getStatus());
        }

        User assignee = userRepository.findById(request.assigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.assigneeId()));

        if (!assignee.isActive()) {
            throw new BusinessRuleException("Cannot assign ticket to a deactivated user");
        }
        if (assignee.getRole() == Role.EMPLOYEE) {
            throw new BusinessRuleException("Tickets can only be assigned to SUPPORT_AGENT or ADMIN users");
        }

        ticket.setAssignedTo(assignee);
        if (ticket.getStatus() == TicketStatus.OPEN) {
            ticket.setStatus(TicketStatus.IN_PROGRESS);
        }

        return TicketResponse.from(ticketRepository.save(ticket));
    }

    @Transactional
    public TicketResponse updateStatus(Long ticketId, UpdateTicketStatusRequest request, String currentUserEmail) {
        User caller = findUserByEmail(currentUserEmail);
        Ticket ticket = findAccessibleTicket(ticketId, caller);

        TicketStatus currentStatus = ticket.getStatus();
        TicketStatus targetStatus = request.status();

        if (currentStatus == targetStatus) {
            throw new InvalidTicketTransitionException("Ticket is already in status " + targetStatus);
        }

        Set<TicketStatus> allowedTargets = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowedTargets.contains(targetStatus)) {
            throw new InvalidTicketTransitionException(
                    "Invalid status transition from " + currentStatus + " to " + targetStatus
            );
        }

        if (caller.getRole() == Role.EMPLOYEE) {
            boolean allowedForEmployee = (currentStatus == TicketStatus.OPEN && targetStatus == TicketStatus.CLOSED)
                    || (currentStatus == TicketStatus.RESOLVED && targetStatus == TicketStatus.CLOSED)
                    || (currentStatus == TicketStatus.RESOLVED && targetStatus == TicketStatus.IN_PROGRESS);
            if (!allowedForEmployee) {
                throw new AccessDeniedException(
                        "Employees are not permitted to transition ticket from " + currentStatus + " to " + targetStatus
                );
            }
        }

        ticket.setStatus(targetStatus);
        applyTransitionSideEffects(ticket, currentStatus, targetStatus, request.resolutionNotes());

        return TicketResponse.from(ticketRepository.save(ticket));
    }

    public Ticket findAccessibleTicket(Long ticketId, User caller) {
        Ticket ticket = findTicketOrThrow(ticketId);
        if (caller.getRole() == Role.EMPLOYEE && !ticket.getCreatedBy().getId().equals(caller.getId())) {
            throw new AccessDeniedException("You do not have permission to access this ticket");
        }
        return ticket;
    }

    private void applyTransitionSideEffects(
            Ticket ticket,
            TicketStatus previousStatus,
            TicketStatus targetStatus,
            String resolutionNotes) {
        if (targetStatus == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(Instant.now());
            if (resolutionNotes != null && !resolutionNotes.isBlank()) {
                ticket.setResolutionNotes(resolutionNotes.trim());
            }
        } else if (targetStatus == TicketStatus.CLOSED) {
            ticket.setClosedAt(Instant.now());
        } else if (targetStatus == TicketStatus.IN_PROGRESS && previousStatus == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(null);
        } else if (targetStatus == TicketStatus.OPEN && previousStatus == TicketStatus.IN_PROGRESS) {
            ticket.setAssignedTo(null);
        }
    }

    private Ticket findTicketOrThrow(Long ticketId) {
        return ticketRepository.findWithUsersById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket", "id", ticketId));
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }
}
