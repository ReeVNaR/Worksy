package com.worksy.modules.messaging.dto;

import com.worksy.modules.messaging.entity.MessageType;
import lombok.Builder;

import java.time.Instant;

/**
 * API representation of a channel or direct message.
 */
@Builder
public record MessageResponse(
        Long id,
        MessageType messageType,
        Long channelId,
        ChannelResponse.ParticipantSummary sender,
        ChannelResponse.ParticipantSummary recipient,
        String content,
        boolean edited,
        Instant readAt,
        Instant createdAt,
        Instant updatedAt
) {
}
