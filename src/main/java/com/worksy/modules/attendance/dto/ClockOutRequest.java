package com.worksy.modules.attendance.dto;

import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

/**
 * Optional target date when clocking out of an active workday.
 */
public record ClockOutRequest(
        @PastOrPresent(message = "Work date cannot be in the future")
        LocalDate workDate
) {
}
