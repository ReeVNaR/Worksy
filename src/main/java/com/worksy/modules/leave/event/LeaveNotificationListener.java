package com.worksy.modules.leave.event;

import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.service.NotificationService;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Bridges committed leave domain events to the Phase 5 Notification service.
 */
@Component
@RequiredArgsConstructor
public class LeaveNotificationListener {

    private static final String REFERENCE_TYPE = "LEAVE_REQUEST";

    private final NotificationService notificationService;
    private final EmployeeRepository employeeRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeaveApplied(LeaveAppliedEvent event) {
        String title = "New Leave Request";
        String message = String.format(
                "%s requested %d day(s) of %s leave (%s to %s).",
                event.applicantName(), event.totalDays(), event.leaveType(), event.startDate(), event.endDate()
        );

        if (event.approverId() != null) {
            notificationService.createNotification(
                    event.approverId(),
                    event.applicantId(),
                    NotificationType.LEAVE_REQUESTED,
                    title,
                    message,
                    REFERENCE_TYPE,
                    event.leaveRequestId()
            );
            return;
        }

        List<Employee> hrManagers = employeeRepository.findByRoleNameIgnoreCaseAndStatusIn(
                "HR_MANAGER",
                List.of(EmployeeStatus.ACTIVE, EmployeeStatus.ON_LEAVE)
        );
        for (Employee hr : hrManagers) {
            if (!hr.getId().equals(event.applicantId())) {
                notificationService.createNotification(
                        hr.getId(),
                        event.applicantId(),
                        NotificationType.LEAVE_REQUESTED,
                        title,
                        message,
                        REFERENCE_TYPE,
                        event.leaveRequestId()
                );
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeaveReviewed(LeaveReviewedEvent event) {
        String title = "Leave Request " + event.decision().name();
        String commentSuffix = event.reviewerComment() != null && !event.reviewerComment().isBlank()
                ? " Comment: " + event.reviewerComment()
                : "";
        String message = String.format(
                "Your %s leave request (%s to %s) was %s by %s.%s",
                event.leaveType(),
                event.startDate(),
                event.endDate(),
                event.decision().name().toLowerCase(),
                event.reviewerName(),
                commentSuffix
        );

        notificationService.createNotification(
                event.applicantId(),
                event.reviewerId(),
                NotificationType.LEAVE_REVIEWED,
                title,
                message,
                REFERENCE_TYPE,
                event.leaveRequestId()
        );
    }
}
