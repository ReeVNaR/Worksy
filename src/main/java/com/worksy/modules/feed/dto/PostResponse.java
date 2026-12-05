package com.worksy.modules.feed.dto;

import com.worksy.modules.feed.entity.PostType;
import com.worksy.modules.feed.entity.ReactionType;
import com.worksy.modules.organization.dto.EmployeeResponse;
import lombok.Builder;

import java.time.Instant;
import java.util.Map;

/**
 * API representation of a social feed post with engagement counts and current-user reaction state.
 */
@Builder
public record PostResponse(
        Long id,
        String title,
        String content,
        PostType postType,
        boolean pinned,
        AuthorSummary author,
        EmployeeResponse.DepartmentSummary department,
        long commentCount,
        long reactionCount,
        Map<ReactionType, Long> reactionCountsByType,
        boolean reactedByCurrentEmployee,
        ReactionType currentEmployeeReaction,
        Instant createdAt,
        Instant updatedAt
) {

    @Builder
    public record AuthorSummary(
            Long id,
            String employeeCode,
            String fullName,
            String jobTitle
    ) {
    }
}
