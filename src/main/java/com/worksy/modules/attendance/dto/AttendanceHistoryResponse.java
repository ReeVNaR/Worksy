package com.worksy.modules.attendance.dto;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

/**
 * Attendance history and summary metrics for a date range.
 */
@Builder
public record AttendanceHistoryResponse(
        LocalDate from,
        LocalDate to,
        long totalDays,
        long presentDays,
        long lateDays,
        long halfDays,
        long totalMinutes,
        List<AttendanceResponse> logs
) {
}
