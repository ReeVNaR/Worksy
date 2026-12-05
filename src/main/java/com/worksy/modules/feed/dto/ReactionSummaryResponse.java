package com.worksy.modules.feed.dto;

import com.worksy.modules.feed.entity.ReactionType;
import lombok.Builder;

import java.util.Map;

/**
 * Aggregated reaction counts and current-employee reaction status for a post.
 */
@Builder
public record ReactionSummaryResponse(
        Long postId,
        long totalCount,
        Map<ReactionType, Long> countsByType,
        boolean reactedByCurrentEmployee,
        ReactionType currentEmployeeReaction
) {
}
