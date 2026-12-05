package com.worksy.modules.attendance.dto;

import com.worksy.modules.attendance.entity.AttendanceStatus;
import com.worksy.modules.attendance.entity.WorkMode;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

/**
 * API representation of a daily attendance log entry.
 */
@Builder
public record AttendanceResponse(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String departmentCode,
        LocalDate workDate,
        Instant clockInAt,
        Instant clockOutAt,
        WorkMode workMode,
        Integer totalMinutes,
        AttendanceStatus status
) {
}
