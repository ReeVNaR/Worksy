package com.worksy.modules.ticketing.dto;

import lombok.Builder;

import java.time.Instant;

/**
 * API representation of a ticket discussion entry or internal agent note.
 */
@Builder
public record TicketCommentResponse(
        Long id,
        Long ticketId,
        String content,
        boolean internalNote,
        TicketResponse.EmployeeSummary author,
        Instant createdAt,
        Instant updatedAt
) {
}
