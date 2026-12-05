package com.worksy.modules.leave.dto;

import com.worksy.modules.leave.entity.LeaveType;
import lombok.Builder;

/**
 * Annual leave balance breakdown for an employee and leave type.
 */
@Builder
public record LeaveBalanceResponse(
        Long id,
        LeaveType leaveType,
        int year,
        int allocatedDays,
        int usedDays,
        int pendingDays,
        int remainingDays
) {
}
