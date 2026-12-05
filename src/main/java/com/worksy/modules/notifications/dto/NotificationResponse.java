package com.worksy.modules.notifications.dto;

import com.worksy.modules.notifications.entity.NotificationType;
import lombok.Builder;

import java.time.Instant;

/**
 * API representation of an in-app notification.
 */
@Builder
public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        String referenceType,
        Long referenceId,
        Long actorId,
        String actorName,
        boolean read,
        Instant readAt,
        Instant createdAt
) {
}
