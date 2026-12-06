package com.worksy.modules.ticketing.mapper;

import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.ticketing.dto.TicketCommentResponse;
import com.worksy.modules.ticketing.dto.TicketResponse;
import com.worksy.modules.ticketing.entity.Ticket;
import com.worksy.modules.ticketing.entity.TicketComment;
import org.springframework.stereotype.Component;

/**
 * Maps ticketing JPA entities to REST response DTOs.
 */
@Component
public class TicketMapper {

    public TicketResponse toTicketResponse(Ticket ticket, long commentCount) {
        Department department = ticket.getDepartment();
        return TicketResponse.builder()
                .id(ticket.getId())
                .ticketNumber(ticket.getTicketNumber())
                .title(ticket.getTitle())
                .description(ticket.getDescription())
                .status(ticket.getStatus())
                .priority(ticket.getPriority())
                .category(ticket.getCategory())
                .reporter(toEmployeeSummary(ticket.getReporter()))
                .assignee(toEmployeeSummary(ticket.getAssignee()))
                .department(department == null ? null : EmployeeResponse.DepartmentSummary.builder()
                        .id(department.getId())
                        .name(department.getName())
                        .code(department.getCode())
                        .build())
                .commentCount(commentCount)
                .resolvedAt(ticket.getResolvedAt())
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .build();
    }

    public TicketCommentResponse toCommentResponse(TicketComment comment) {
        return TicketCommentResponse.builder()
                .id(comment.getId())
                .ticketId(comment.getTicket().getId())
                .content(comment.getContent())
                .internalNote(comment.isInternalNote())
                .author(toEmployeeSummary(comment.getAuthor()))
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }

    private TicketResponse.EmployeeSummary toEmployeeSummary(Employee employee) {
        if (employee == null) {
            return null;
        }
        return TicketResponse.EmployeeSummary.builder()
                .id(employee.getId())
                .employeeCode(employee.getEmployeeCode())
                .fullName(employee.getFirstName() + " " + employee.getLastName())
                .build();
    }
}
