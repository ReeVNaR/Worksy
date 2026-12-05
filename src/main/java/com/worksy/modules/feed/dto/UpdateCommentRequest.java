package com.worksy.modules.feed.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for editing an existing comment.
 */
public record UpdateCommentRequest(
        @NotBlank(message = "Comment content is required")
        String content
) {
}
