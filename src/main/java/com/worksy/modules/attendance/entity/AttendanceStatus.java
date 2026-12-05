package com.worksy.modules.attendance.entity;

/**
 * Daily attendance classification derived from clock-in timing and worked duration.
 */
public enum AttendanceStatus {
    PRESENT,
    HALF_DAY,
    LATE
}
