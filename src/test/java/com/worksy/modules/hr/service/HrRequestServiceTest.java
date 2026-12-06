package com.worksy.modules.hr.service;

import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.modules.hr.dto.CreateHrRequest;
import com.worksy.modules.hr.dto.HrRequestResponse;
import com.worksy.modules.hr.dto.ReviewHrRequest;
import com.worksy.modules.hr.entity.HrRequest;
import com.worksy.modules.hr.entity.HrRequestStatus;
import com.worksy.modules.hr.entity.HrRequestType;
import com.worksy.modules.hr.event.HrRequestNotificationListener;
import com.worksy.modules.hr.event.HrRequestReviewedEvent;
import com.worksy.modules.hr.event.HrRequestSubmittedEvent;
import com.worksy.modules.hr.repository.HrRequestRepository;
import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.service.NotificationService;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HrRequestServiceTest {

    @Mock
    private HrRequestRepository hrRequestRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private NotificationService notificationService;

    private HrRequestService hrRequestService;
    private HrRequestNotificationListener listener;

    private Employee employee;
    private Employee hrManager;

    @BeforeEach
    void setUp() {
        hrRequestService = new HrRequestService(hrRequestRepository, employeeRepository, eventPublisher);
        listener = new HrRequestNotificationListener(notificationService, employeeRepository);

        Department eng = Department.builder().name("Engineering").code("ENG").build();
        eng.setId(1L);
        employee = buildEmployee(10L, "emp@worksy.com", "EMPLOYEE", eng);
        hrManager = buildEmployee(20L, "hr@worksy.com", "HR_MANAGER", eng);
    }

    @Test
    void submitRequest_generatesNumberValidatesDatesAndEmitsEvent() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        when(hrRequestRepository.existsByRequestNumber(any())).thenReturn(false);
        when(hrRequestRepository.save(any(HrRequest.class))).thenAnswer(inv -> {
            HrRequest r = inv.getArgument(0);
            r.setId(100L);
            return r;
        });

        assertThatThrownBy(() -> hrRequestService.submitRequest(
                new CreateHrRequest(HrRequestType.REMOTE_WORK, "WFH", "Out of town",
                        LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 5)),
                "emp@worksy.com"
        )).isInstanceOf(BadRequestException.class);

        HrRequestResponse created = hrRequestService.submitRequest(
                new CreateHrRequest(HrRequestType.DOCUMENT, "Employment letter", "Need visa letter", null, null),
                "emp@worksy.com"
        );

        assertThat(created.requestNumber()).startsWith("HRR-");
        assertThat(created.status()).isEqualTo(HrRequestStatus.PENDING);
        verify(eventPublisher).publishEvent(any(HrRequestSubmittedEvent.class));
    }

    @Test
    void reviewRequest_enforcesHrRoleBlocksSelfReviewAndHandlesTransitions() {
        HrRequest hrRequest = HrRequest.builder()
                .requestNumber("HRR-0001")
                .employee(employee)
                .requestType(HrRequestType.REIMBURSEMENT)
                .status(HrRequestStatus.PENDING)
                .subject("Monitor arm")
                .details("Ergonomic stand receipt")
                .build();
        hrRequest.setId(50L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        assertThatThrownBy(() -> hrRequestService.reviewRequest(
                50L, new ReviewHrRequest(HrRequestStatus.APPROVED, null), "emp@worksy.com"))
                .isInstanceOf(AccessDeniedException.class);

        HrRequest ownHrRequest = HrRequest.builder()
                .requestNumber("HRR-0002")
                .employee(hrManager)
                .requestType(HrRequestType.PAYROLL)
                .status(HrRequestStatus.PENDING)
                .subject("Tax form")
                .details("Update pan")
                .build();
        ownHrRequest.setId(51L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("hr@worksy.com")).thenReturn(Optional.of(hrManager));
        when(hrRequestRepository.findWithDetailsById(51L)).thenReturn(Optional.of(ownHrRequest));
        assertThatThrownBy(() -> hrRequestService.reviewRequest(
                51L, new ReviewHrRequest(HrRequestStatus.APPROVED, null), "hr@worksy.com"))
                .isInstanceOf(AccessDeniedException.class);

        when(hrRequestRepository.findWithDetailsById(50L)).thenReturn(Optional.of(hrRequest));
        when(hrRequestRepository.save(hrRequest)).thenReturn(hrRequest);

        HrRequestResponse approved = hrRequestService.reviewRequest(
                50L, new ReviewHrRequest(HrRequestStatus.APPROVED, "Reimbursed in payroll"), "hr@worksy.com");
        assertThat(approved.status()).isEqualTo(HrRequestStatus.APPROVED);
        assertThat(approved.reviewedAt()).isNotNull();
        verify(eventPublisher).publishEvent(any(HrRequestReviewedEvent.class));

        assertThatThrownBy(() -> hrRequestService.reviewRequest(
                50L, new ReviewHrRequest(HrRequestStatus.REJECTED, "Too late"), "hr@worksy.com"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void notificationListenerDispatchesHrSubmissionAndReviewNotifications() {
        when(employeeRepository.findByRoleNameIgnoreCaseAndStatusIn(eq("HR_MANAGER"), any()))
                .thenReturn(List.of(hrManager));

        listener.onHrRequestSubmitted(new HrRequestSubmittedEvent(
                50L, "HRR-0001", 10L, "User10 Test", HrRequestType.DOCUMENT, "Employment letter"));
        verify(notificationService).createNotification(
                eq(20L), eq(10L), eq(NotificationType.HR_REQUEST_SUBMITTED), any(), any(), eq("HR_REQUEST"), eq(50L));

        listener.onHrRequestReviewed(new HrRequestReviewedEvent(
                50L, "HRR-0001", 10L, 20L, "HR", HrRequestStatus.APPROVED, "Employment letter"));
        verify(notificationService).createNotification(
                eq(10L), eq(20L), eq(NotificationType.HR_REQUEST_REVIEWED), any(), any(), eq("HR_REQUEST"), eq(50L));
    }

    private Employee buildEmployee(Long id, String email, String roleName, Department dept) {
        Role role = Role.builder().name(roleName).build();
        role.setId(id);
        Employee emp = Employee.builder()
                .employeeCode("EMP-" + id)
                .firstName("User" + id)
                .lastName("Test")
                .email(email)
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(dept)
                .role(role)
                .build();
        emp.setId(id);
        return emp;
    }
}
