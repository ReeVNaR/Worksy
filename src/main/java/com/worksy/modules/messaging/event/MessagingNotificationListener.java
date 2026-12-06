package com.worksy.modules.messaging.event;

import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bridges committed direct-message events to the Phase 5 Notification service.
 */
@Component
@RequiredArgsConstructor
public class MessagingNotificationListener {

    private static final String REFERENCE_TYPE = "DIRECT_MESSAGE";

    private final NotificationService notificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDirectMessageSent(DirectMessageSentEvent event) {
        String title = "New message from " + event.senderName();
        notificationService.createNotification(
                event.recipientId(),
                event.senderId(),
                NotificationType.DIRECT_MESSAGE,
                title,
                event.preview(),
                REFERENCE_TYPE,
                event.messageId()
        );
    }
}
