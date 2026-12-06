package com.worksy.modules.hr.dto;

import com.worksy.modules.hr.entity.HrRequestType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload for submitting an HR service or approval request.
 */
public record CreateHrRequest(
        @NotNull(message = "Request type is required")
        HrRequestType requestType,

        @NotBlank(message = "Subject is required")
        @Size(max = 200, message = "Subject must not exceed 200 characters")
        String subject,

        @NotBlank(message = "Details are required")
        String details,

        LocalDate startDate,

        LocalDate endDate
) {
}
