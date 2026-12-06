package com.worksy.modules.messaging.dto;

import com.worksy.modules.messaging.entity.ChannelType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Payload for creating a communication channel.
 */
public record CreateChannelRequest(
        @NotBlank(message = "Channel name is required")
        @Size(max = 100, message = "Channel name must not exceed 100 characters")
        String name,

        @Size(max = 100, message = "Channel slug must not exceed 100 characters")
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug must be lowercase alphanumeric with hyphens")
        String slug,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        ChannelType channelType,

        @Positive(message = "Department ID must be positive")
        Long departmentId
) {
}
