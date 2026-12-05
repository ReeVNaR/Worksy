package com.worksy.modules.leave.dto;

import com.worksy.modules.leave.entity.LeaveStatus;
import com.worksy.modules.leave.entity.LeaveType;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

/**
 * API representation of a leave request.
 */
@Builder
public record LeaveRequestResponse(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        Long approverId,
        String approverName,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int totalDays,
        String reason,
        LeaveStatus status,
        String reviewerComment,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
