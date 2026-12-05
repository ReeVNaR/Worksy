package com.worksy.modules.leave.event;

import com.worksy.modules.leave.entity.LeaveStatus;
import com.worksy.modules.leave.entity.LeaveType;

import java.time.LocalDate;

/**
 * Domain event published when a pending leave request is approved or rejected.
 */
public record LeaveReviewedEvent(
        Long leaveRequestId,
        Long applicantId,
        Long reviewerId,
        String reviewerName,
        LeaveStatus decision,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        String reviewerComment
) {
}
