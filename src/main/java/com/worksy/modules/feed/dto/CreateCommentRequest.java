package com.worksy.modules.feed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * Payload for adding a comment or threaded reply to a post.
 */
public record CreateCommentRequest(
        @NotBlank(message = "Comment content is required")
        String content,

        @Positive(message = "Parent comment ID must be positive")
        Long parentCommentId
) {
}
