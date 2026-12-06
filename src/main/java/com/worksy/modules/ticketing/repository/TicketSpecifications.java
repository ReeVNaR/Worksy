package com.worksy.modules.ticketing.repository;

import com.worksy.modules.ticketing.entity.Ticket;
import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketPriority;
import com.worksy.modules.ticketing.entity.TicketStatus;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * JPA Criteria specifications for filtering helpdesk ticket queues.
 */
public final class TicketSpecifications {

    private TicketSpecifications() {
    }

    public static Specification<Ticket> withFilters(
            String search,
            TicketStatus status,
            TicketPriority priority,
            TicketCategory category,
            Long reporterId,
            Long assigneeId,
            Long departmentId,
            Boolean unassignedOnly
    ) {
        Specification<Ticket> spec = (root, query, cb) -> cb.conjunction();

        if (StringUtils.hasText(search)) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("ticketNumber")), pattern),
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern)
            ));
        }

        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }

        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }

        if (category != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), category));
        }

        if (reporterId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("reporter").get("id"), reporterId));
        }

        if (assigneeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId));
        }

        if (departmentId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }

        if (Boolean.TRUE.equals(unassignedOnly)) {
            spec = spec.and((root, query, cb) -> cb.isNull(root.get("assignee")));
        }

        return spec;
    }
}
