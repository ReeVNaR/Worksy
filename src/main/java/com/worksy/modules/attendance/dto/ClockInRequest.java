package com.worksy.modules.attendance.dto;

import com.worksy.modules.attendance.entity.WorkMode;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

/**
 * Optional parameters when clocking in for a workday.
 */
public record ClockInRequest(
        WorkMode workMode,

        @PastOrPresent(message = "Work date cannot be in the future")
        LocalDate workDate
) {
}
