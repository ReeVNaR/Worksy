package com.worksy.modules.feed.dto;

import lombok.Builder;

import java.time.Instant;

/**
 * API representation of a post comment or reply.
 */
@Builder
public record CommentResponse(
        Long id,
        Long postId,
        Long parentCommentId,
        String content,
        PostResponse.AuthorSummary author,
        long replyCount,
        Instant createdAt,
        Instant updatedAt
) {
}
