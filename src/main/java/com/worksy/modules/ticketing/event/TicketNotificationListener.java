package com.worksy.modules.ticketing.event;

import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bridges committed ticket domain events to the Phase 5 Notification service.
 */
@Component
@RequiredArgsConstructor
public class TicketNotificationListener {

    private static final String REFERENCE_TYPE = "TICKET";

    private final NotificationService notificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTicketAssigned(TicketAssignedEvent event) {
        String title = "Ticket Assigned: " + event.ticketNumber();
        String message = String.format(
                "%s assigned ticket %s (%s) to you.",
                event.assignedByName(), event.ticketNumber(), event.title()
        );
        notificationService.createNotification(
                event.assigneeId(),
                event.assignedById(),
                NotificationType.TICKET_ASSIGNED,
                title,
                message,
                REFERENCE_TYPE,
                event.ticketId()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTicketResolved(TicketResolvedEvent event) {
        String title = "Ticket Resolved: " + event.ticketNumber();
        String message = String.format(
                "Your ticket %s (%s) was resolved by %s.",
                event.ticketNumber(), event.title(), event.resolvedByName()
        );
        notificationService.createNotification(
                event.reporterId(),
                event.resolvedById(),
                NotificationType.TICKET_RESOLVED,
                title,
                message,
                REFERENCE_TYPE,
                event.ticketId()
        );
    }
}
