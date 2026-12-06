package com.worksy.modules.ticketing.repository;

import com.worksy.modules.ticketing.entity.Ticket;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    @EntityGraph(attributePaths = {"reporter", "assignee", "department"})
    Optional<Ticket> findWithDetailsById(Long id);

    boolean existsByTicketNumber(String ticketNumber);
}
