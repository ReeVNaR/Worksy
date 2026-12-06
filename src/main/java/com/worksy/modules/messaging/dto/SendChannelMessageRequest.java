package com.worksy.modules.messaging.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for posting a message inside a channel.
 */
public record SendChannelMessageRequest(
        @NotBlank(message = "Message content is required")
        String content
) {
}
