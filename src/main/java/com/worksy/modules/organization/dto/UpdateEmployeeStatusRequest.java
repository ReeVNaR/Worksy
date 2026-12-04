package com.worksy.modules.organization.dto;

import com.worksy.modules.organization.entity.EmployeeStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Payload for changing an employee's lifecycle status (e.g., deactivation).
 */
public record UpdateEmployeeStatusRequest(
        @NotNull(message = "Status is required")
        EmployeeStatus status
) {
}
