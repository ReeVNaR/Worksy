package com.worksy.modules.messaging.event;

/**
 * Domain event published when an employee sends a direct message to another employee.
 */
public record DirectMessageSentEvent(
        Long messageId,
        Long senderId,
        String senderName,
        Long recipientId,
        String preview
) {
}
