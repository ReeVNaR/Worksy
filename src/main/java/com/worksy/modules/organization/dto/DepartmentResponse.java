package com.worksy.modules.organization.dto;

import lombok.Builder;

import java.time.Instant;

/**
 * API representation of an organizational department.
 */
@Builder
public record DepartmentResponse(
        Long id,
        String name,
        String code,
        String description,
        EmployeeResponse.ManagerSummary manager,
        long employeeCount,
        Instant createdAt,
        Instant updatedAt
) {
}
