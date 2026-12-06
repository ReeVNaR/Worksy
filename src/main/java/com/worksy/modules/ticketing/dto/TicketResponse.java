package com.worksy.modules.ticketing.dto;

import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketPriority;
import com.worksy.modules.ticketing.entity.TicketStatus;
import lombok.Builder;

import java.time.Instant;

/**
 * API representation of a workplace issue ticket.
 */
@Builder
public record TicketResponse(
        Long id,
        String ticketNumber,
        String title,
        String description,
        TicketStatus status,
        TicketPriority priority,
        TicketCategory category,
        EmployeeSummary reporter,
        EmployeeSummary assignee,
        EmployeeResponse.DepartmentSummary department,
        long commentCount,
        Instant resolvedAt,
        Instant createdAt,
        Instant updatedAt
) {

    @Builder
    public record EmployeeSummary(
            Long id,
            String employeeCode,
            String fullName
    ) {
    }
}
