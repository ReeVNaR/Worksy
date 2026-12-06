package com.worksy.modules.ticketing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Payload for assigning a ticket to a support agent or administrator.
 */
public record AssignTicketRequest(
        @NotNull(message = "Assignee ID is required")
        @Positive(message = "Assignee ID must be positive")
        Long assigneeId
) {
}
