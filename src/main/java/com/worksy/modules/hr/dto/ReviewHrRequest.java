package com.worksy.modules.hr.dto;

import com.worksy.modules.hr.entity.HrRequestStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Payload for HR review transitions ({@code IN_REVIEW}, {@code APPROVED}, or {@code REJECTED}).
 */
public record ReviewHrRequest(
        @NotNull(message = "Decision is required")
        HrRequestStatus decision,

        String reviewerNotes
) {
}
