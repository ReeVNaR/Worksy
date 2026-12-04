package com.worksy.modules.organization.dto;

import com.worksy.modules.organization.entity.EmployeeStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload for creating a new employee profile.
 */
public record CreateEmployeeRequest(
        @NotBlank(message = "Employee code is required")
        @Size(max = 30, message = "Employee code must not exceed 30 characters")
        String employeeCode,

        @NotBlank(message = "First name is required")
        @Size(max = 80, message = "First name must not exceed 80 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 80, message = "Last name must not exceed 80 characters")
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @Size(max = 100, message = "Job title must not exceed 100 characters")
        String jobTitle,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        String phone,

        EmployeeStatus status,

        @NotNull(message = "Hire date is required")
        @PastOrPresent(message = "Hire date cannot be in the future")
        LocalDate hireDate,

        @NotNull(message = "Department ID is required")
        @Positive(message = "Department ID must be positive")
        Long departmentId,

        @NotNull(message = "Role ID is required")
        @Positive(message = "Role ID must be positive")
        Long roleId,

        @Positive(message = "Manager ID must be positive")
        Long managerId,

        @Size(min = 8, max = 100, message = "Initial password must be between 8 and 100 characters")
        String initialPassword
) {
    public CreateEmployeeRequest(
            String employeeCode,
            String firstName,
            String lastName,
            String email,
            String jobTitle,
            String phone,
            EmployeeStatus status,
            LocalDate hireDate,
            Long departmentId,
            Long roleId,
            Long managerId
    ) {
        this(employeeCode, firstName, lastName, email, jobTitle, phone, status, hireDate, departmentId, roleId, managerId, null);
    }
}
