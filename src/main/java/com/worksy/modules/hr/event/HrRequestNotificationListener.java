package com.worksy.modules.hr.event;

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
 * Bridges committed HR request events to the Phase 5 Notification service.
 */
@Component
@RequiredArgsConstructor
public class HrRequestNotificationListener {

    private static final String REFERENCE_TYPE = "HR_REQUEST";

    private final NotificationService notificationService;
    private final EmployeeRepository employeeRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHrRequestSubmitted(HrRequestSubmittedEvent event) {
        List<Employee> hrManagers = employeeRepository.findByRoleNameIgnoreCaseAndStatusIn(
                "HR_MANAGER",
                List.of(EmployeeStatus.ACTIVE, EmployeeStatus.ON_LEAVE)
        );
        String title = "New HR Request: " + event.requestNumber();
        String message = String.format(
                "%s submitted a %s request (%s).",
                event.applicantName(), event.requestType(), event.subject()
        );

        for (Employee hr : hrManagers) {
            if (!hr.getId().equals(event.applicantId())) {
                notificationService.createNotification(
                        hr.getId(),
                        event.applicantId(),
                        NotificationType.HR_REQUEST_SUBMITTED,
                        title,
                        message,
                        REFERENCE_TYPE,
                        event.hrRequestId()
                );
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHrRequestReviewed(HrRequestReviewedEvent event) {
        String title = "HR Request " + event.decision().name() + ": " + event.requestNumber();
        String message = String.format(
                "Your HR request %s (%s) was %s by %s.",
                event.requestNumber(), event.subject(), event.decision().name().toLowerCase(), event.reviewerName()
        );
        notificationService.createNotification(
                event.applicantId(),
                event.reviewerId(),
                NotificationType.HR_REQUEST_REVIEWED,
                title,
                message,
                REFERENCE_TYPE,
                event.hrRequestId()
        );
    }
}
