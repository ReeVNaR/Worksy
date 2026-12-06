package com.worksy.modules.messaging.dto;

import com.worksy.modules.messaging.entity.ChannelType;
import com.worksy.modules.organization.dto.EmployeeResponse;
import lombok.Builder;

import java.time.Instant;

/**
 * API representation of a communication channel.
 */
@Builder
public record ChannelResponse(
        Long id,
        String name,
        String slug,
        String description,
        ChannelType channelType,
        EmployeeResponse.DepartmentSummary department,
        ParticipantSummary createdBy,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {

    @Builder
    public record ParticipantSummary(
            Long id,
            String employeeCode,
            String fullName
    ) {
    }
}
