package com.worksy.modules.ticketing.dto;

import com.worksy.modules.ticketing.entity.TicketStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Payload for advancing a ticket through the helpdesk workflow.
 */
public record UpdateTicketStatusRequest(
        @NotNull(message = "Status is required")
        TicketStatus status
) {
}
