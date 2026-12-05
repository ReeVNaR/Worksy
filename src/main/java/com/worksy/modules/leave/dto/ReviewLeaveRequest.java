package com.worksy.modules.leave.dto;

import com.worksy.modules.leave.entity.LeaveStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for approving or rejecting a pending leave request.
 */
public record ReviewLeaveRequest(
        @NotNull(message = "Decision is required")
        LeaveStatus decision,

        @Size(max = 500, message = "Reviewer comment must not exceed 500 characters")
        String reviewerComment
) {
}
