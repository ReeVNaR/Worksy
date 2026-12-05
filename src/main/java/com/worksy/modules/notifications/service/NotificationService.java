package com.worksy.modules.notifications.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.notifications.dto.NotificationResponse;
import com.worksy.modules.notifications.entity.Notification;
import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.repository.NotificationRepository;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Persists and queries in-app notifications for employees.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmployeeRepository employeeRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificationResponse createNotification(
            Long recipientId,
            Long actorId,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId
    ) {
        Employee recipient = employeeRepository.findById(recipientId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification recipient not found: " + recipientId));
        Employee actor = actorId != null ? employeeRepository.findById(actorId).orElse(null) : null;

        Notification saved = notificationRepository.save(Notification.builder()
                .recipient(recipient)
                .actor(actor)
                .type(type)
                .title(title)
                .message(message)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .build());

        return toResponse(saved);
    }

    public PagedResponse<NotificationResponse> getMyNotifications(String currentEmail, Pageable pageable) {
        Employee current = resolveEmployee(currentEmail);
        Page<Notification> page = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(current.getId(), pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    public long getUnreadCount(String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        return notificationRepository.countByRecipientIdAndReadFalse(current.getId());
    }

    @Transactional
    public NotificationResponse markAsRead(Long id, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        Notification notification = notificationRepository.findByIdAndRecipientId(id, current.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    private Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    private NotificationResponse toResponse(Notification n) {
        Employee actor = n.getActor();
        return NotificationResponse.builder()
                .id(n.getId())
                .type(n.getType())
                .title(n.getTitle())
                .message(n.getMessage())
                .referenceType(n.getReferenceType())
                .referenceId(n.getReferenceId())
                .actorId(actor != null ? actor.getId() : null)
                .actorName(actor != null ? actor.getFirstName() + " " + actor.getLastName() : null)
                .read(n.isRead())
                .readAt(n.getReadAt())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
