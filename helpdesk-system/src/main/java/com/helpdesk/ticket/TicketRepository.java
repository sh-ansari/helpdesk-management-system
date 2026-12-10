package com.helpdesk.ticket;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    @Override
    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Page<Ticket> findAll(@Nullable Specification<Ticket> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Optional<Ticket> findWithUsersById(Long id);

    @Query("SELECT t.status, COUNT(t) FROM Ticket t GROUP BY t.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT t.status, COUNT(t) FROM Ticket t WHERE t.createdBy.id = :creatorId GROUP BY t.status")
    List<Object[]> countGroupedByStatusForCreator(@Param("creatorId") Long creatorId);

    @Query("SELECT t.priority, COUNT(t) FROM Ticket t GROUP BY t.priority")
    List<Object[]> countGroupedByPriority();

    @Query("SELECT t.priority, COUNT(t) FROM Ticket t WHERE t.createdBy.id = :creatorId GROUP BY t.priority")
    List<Object[]> countGroupedByPriorityForCreator(@Param("creatorId") Long creatorId);

    @Query("SELECT t.category, COUNT(t) FROM Ticket t GROUP BY t.category")
    List<Object[]> countGroupedByCategory();

    @Query("SELECT t.category, COUNT(t) FROM Ticket t WHERE t.createdBy.id = :creatorId GROUP BY t.category")
    List<Object[]> countGroupedByCategoryForCreator(@Param("creatorId") Long creatorId);

    long countByAssignedToIsNullAndStatusIn(Collection<TicketStatus> statuses);

    long countByCreatedByIdAndAssignedToIsNullAndStatusIn(Long createdById, Collection<TicketStatus> statuses);

    long countByAssignedToIdAndStatusIn(Long assignedToId, Collection<TicketStatus> statuses);

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    List<Ticket> findTop5ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    List<Ticket> findTop5ByCreatedByIdOrderByCreatedAtDesc(Long createdById);
}
