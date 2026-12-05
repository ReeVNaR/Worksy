package com.worksy.modules.feed.dto;

import com.worksy.modules.feed.entity.PostType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Payload for updating an existing social feed post.
 */
public record UpdatePostRequest(
        @Size(max = 200, message = "Title must not exceed 200 characters")
        String title,

        @NotBlank(message = "Post content is required")
        String content,

        PostType postType,

        @Positive(message = "Department ID must be positive")
        Long departmentId,

        Boolean pinned
) {
}
