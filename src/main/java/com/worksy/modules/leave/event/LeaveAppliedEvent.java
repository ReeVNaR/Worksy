package com.worksy.modules.leave.event;

import com.worksy.modules.leave.entity.LeaveType;

import java.time.LocalDate;

/**
 * Domain event published when an employee submits a new leave request.
 */
public record LeaveAppliedEvent(
        Long leaveRequestId,
        Long applicantId,
        String applicantName,
        Long approverId,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int totalDays
) {
}
