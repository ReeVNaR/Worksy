package com.worksy.modules.messaging.mapper;

import com.worksy.modules.messaging.dto.ChannelResponse;
import com.worksy.modules.messaging.dto.MessageResponse;
import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import org.springframework.stereotype.Component;

/**
 * Maps channel and message JPA entities to REST response DTOs.
 */
@Component
public class MessagingMapper {

    public ChannelResponse toChannelResponse(Channel channel) {
        Department department = channel.getDepartment();
        return ChannelResponse.builder()
                .id(channel.getId())
                .name(channel.getName())
                .slug(channel.getSlug())
                .description(channel.getDescription())
                .channelType(channel.getChannelType())
                .department(department == null ? null : EmployeeResponse.DepartmentSummary.builder()
                        .id(department.getId())
                        .name(department.getName())
                        .code(department.getCode())
                        .build())
                .createdBy(toParticipantSummary(channel.getCreatedBy()))
                .archived(channel.isArchived())
                .createdAt(channel.getCreatedAt())
                .updatedAt(channel.getUpdatedAt())
                .build();
    }

    public MessageResponse toMessageResponse(Message message) {
        return MessageResponse.builder()
                .id(message.getId())
                .messageType(message.getMessageType())
                .channelId(message.getChannel() != null ? message.getChannel().getId() : null)
                .sender(toParticipantSummary(message.getSender()))
                .recipient(toParticipantSummary(message.getRecipient()))
                .content(message.getContent())
                .edited(message.isEdited())
                .readAt(message.getReadAt())
                .createdAt(message.getCreatedAt())
                .updatedAt(message.getUpdatedAt())
                .build();
    }

    private ChannelResponse.ParticipantSummary toParticipantSummary(Employee employee) {
        if (employee == null) {
            return null;
        }
        return ChannelResponse.ParticipantSummary.builder()
                .id(employee.getId())
                .employeeCode(employee.getEmployeeCode())
                .fullName(employee.getFirstName() + " " + employee.getLastName())
                .build();
    }
}
