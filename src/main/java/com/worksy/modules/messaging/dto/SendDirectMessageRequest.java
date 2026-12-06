package com.worksy.modules.messaging.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Payload for sending a direct message to another employee.
 */
public record SendDirectMessageRequest(
        @NotNull(message = "Recipient ID is required")
        @Positive(message = "Recipient ID must be positive")
        Long recipientId,

        @NotBlank(message = "Message content is required")
        String content
) {
}
