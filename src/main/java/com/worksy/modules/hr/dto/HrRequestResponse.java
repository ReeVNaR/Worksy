package com.worksy.modules.hr.dto;

import com.worksy.modules.hr.entity.HrRequestStatus;
import com.worksy.modules.hr.entity.HrRequestType;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

/**
 * API representation of an employee HR request.
 */
@Builder
public record HrRequestResponse(
        Long id,
        String requestNumber,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String departmentCode,
        Long reviewerId,
        String reviewerName,
        HrRequestType requestType,
        HrRequestStatus status,
        String subject,
        String details,
        LocalDate startDate,
        LocalDate endDate,
        String reviewerNotes,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
