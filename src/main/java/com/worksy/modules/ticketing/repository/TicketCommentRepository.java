package com.worksy.modules.ticketing.repository;

import com.worksy.modules.ticketing.entity.TicketComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {

    @EntityGraph(attributePaths = {"author"})
    Page<TicketComment> findByTicketId(Long ticketId, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    Page<TicketComment> findByTicketIdAndInternalNoteFalse(Long ticketId, Pageable pageable);

    long countByTicketId(Long ticketId);

    long countByTicketIdAndInternalNoteFalse(Long ticketId);
}
