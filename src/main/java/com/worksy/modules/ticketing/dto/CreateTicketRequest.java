package com.worksy.modules.ticketing.dto;

import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Payload for submitting a workplace issue ticket.
 */
public record CreateTicketRequest(
        @NotBlank(message = "Subject is required")
        @Size(max = 200, message = "Subject must not exceed 200 characters")
        String title,

        @NotBlank(message = "Description is required")
        String description,

        @NotNull(message = "Category is required")
        TicketCategory category,

        TicketPriority priority,

        @Positive(message = "Department ID must be positive")
        Long departmentId
) {
}
