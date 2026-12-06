package com.worksy.modules.ticketing.event;

/**
 * Domain event published when a ticket is assigned to a support agent.
 */
public record TicketAssignedEvent(
        Long ticketId,
        String ticketNumber,
        String title,
        Long assigneeId,
        Long assignedById,
        String assignedByName
) {
}
