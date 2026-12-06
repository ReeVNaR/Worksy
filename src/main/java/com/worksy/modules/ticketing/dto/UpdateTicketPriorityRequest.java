package com.worksy.modules.ticketing.dto;

import com.worksy.modules.ticketing.entity.TicketPriority;
import jakarta.validation.constraints.NotNull;

/**
 * Payload for updating a ticket's priority during triage.
 */
public record UpdateTicketPriorityRequest(
        @NotNull(message = "Priority is required")
        TicketPriority priority
) {
}
