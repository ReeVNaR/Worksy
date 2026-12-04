package com.worksy.modules.organization.dto;

import com.worksy.modules.organization.entity.EmployeeStatus;
import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

/**
 * API representation of an employee without exposing JPA entities or sensitive credentials.
 */
@Builder
public record EmployeeResponse(
        Long id,
        String employeeCode,
        String firstName,
        String lastName,
        String email,
        String jobTitle,
        String phone,
        EmployeeStatus status,
        LocalDate hireDate,
        DepartmentSummary department,
        RoleSummary role,
        ManagerSummary manager,
        Instant createdAt,
        Instant updatedAt
) {

    @Builder
    public record DepartmentSummary(Long id, String name, String code) {
    }

    @Builder
    public record RoleSummary(Long id, String name) {
    }

    @Builder
    public record ManagerSummary(Long id, String employeeCode, String fullName) {
    }
}
