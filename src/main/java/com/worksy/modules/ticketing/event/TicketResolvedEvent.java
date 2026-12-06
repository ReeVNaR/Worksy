package com.worksy.modules.ticketing.event;

/**
 * Domain event published when a workplace ticket transitions to RESOLVED.
 */
public record TicketResolvedEvent(
        Long ticketId,
        String ticketNumber,
        String title,
        Long reporterId,
        Long resolvedById,
        String resolvedByName
) {
}
