package com.worksy.modules.ticketing.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for posting a public comment or internal agent note on a ticket.
 */
public record CreateTicketCommentRequest(
        @NotBlank(message = "Comment content is required")
        String content,

        boolean internalNote
) {
}
