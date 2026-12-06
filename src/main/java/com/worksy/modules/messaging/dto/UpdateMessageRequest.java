package com.worksy.modules.messaging.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for editing an existing message.
 */
public record UpdateMessageRequest(
        @NotBlank(message = "Message content is required")
        String content
) {
}
