package com.worksy.modules.leave.service;

import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.modules.leave.dto.ApplyLeaveRequest;
import com.worksy.modules.leave.dto.LeaveRequestResponse;
import com.worksy.modules.leave.dto.ReviewLeaveRequest;
import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveRequest;
import com.worksy.modules.leave.entity.LeaveStatus;
import com.worksy.modules.leave.entity.LeaveType;
import com.worksy.modules.leave.event.LeaveAppliedEvent;
import com.worksy.modules.leave.event.LeaveNotificationListener;
import com.worksy.modules.leave.event.LeaveReviewedEvent;
import com.worksy.modules.leave.repository.LeaveBalanceRepository;
import com.worksy.modules.leave.repository.LeaveRequestRepository;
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
class LeaveServiceTest {

    @Mock
    private LeaveBalanceRepository leaveBalanceRepository;
    @Mock
    private LeaveRequestRepository leaveRequestRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private NotificationService notificationService;

    private LeaveService leaveService;
    private LeaveNotificationListener listener;

    private Employee manager;
    private Employee employee;
    private Employee hrManager;
    private LeaveBalance annualBalance;

    @BeforeEach
    void setUp() {
        leaveService = new LeaveService(
                leaveBalanceRepository,
                leaveRequestRepository,
                employeeRepository,
                eventPublisher
        );
        listener = new LeaveNotificationListener(notificationService, employeeRepository);

        Department eng = Department.builder().name("Engineering").code("ENG").build();
        eng.setId(1L);

        manager = buildEmployee(1L, "mgr@worksy.com", "DEPT_MANAGER", eng, null);
        employee = buildEmployee(2L, "emp@worksy.com", "EMPLOYEE", eng, manager);
        hrManager = buildEmployee(3L, "hr@worksy.com", "HR_MANAGER", eng, null);

        annualBalance = LeaveBalance.builder()
                .employee(employee)
                .leaveType(LeaveType.ANNUAL)
                .year(2026)
                .allocatedDays(15)
                .usedDays(2)
                .pendingDays(3)
                .build();
        annualBalance.setId(10L);
    }

    @Test
    void applyLeave_reservesPendingDaysAndPublishesEvent() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                eq(2L), any(), any(), any())).thenReturn(false);
        when(leaveBalanceRepository.findByEmployeeIdAndLeaveTypeAndYear(2L, LeaveType.ANNUAL, 2026))
                .thenReturn(Optional.of(annualBalance));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> {
            LeaveRequest saved = inv.getArgument(0);
            saved.setId(50L);
            return saved;
        });

        LeaveRequestResponse response = leaveService.applyLeave(
                "emp@worksy.com",
                new ApplyLeaveRequest(
                        LeaveType.ANNUAL,
                        LocalDate.of(2026, 7, 1),
                        LocalDate.of(2026, 7, 3),
                        "Family trip"
                )
        );

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.totalDays()).isEqualTo(3);
        assertThat(response.approverId()).isEqualTo(1L);
        assertThat(annualBalance.getPendingDays()).isEqualTo(6);
        assertThat(annualBalance.getRemainingDays()).isEqualTo(7);
        verify(eventPublisher).publishEvent(any(LeaveAppliedEvent.class));
    }

    @Test
    void applyLeave_rejectsOverlapWith409WithoutAlteringPendingDays() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                eq(2L), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> leaveService.applyLeave(
                "emp@worksy.com",
                new ApplyLeaveRequest(
                        LeaveType.ANNUAL,
                        LocalDate.of(2026, 7, 1),
                        LocalDate.of(2026, 7, 2),
                        "Overlap"
                )
        )).isInstanceOf(ConflictException.class);

        assertThat(annualBalance.getPendingDays()).isEqualTo(3);
    }

    @Test
    void applyLeave_rejectsInsufficientBalanceWith400() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                eq(2L), any(), any(), any())).thenReturn(false);
        when(leaveBalanceRepository.findByEmployeeIdAndLeaveTypeAndYear(2L, LeaveType.ANNUAL, 2026))
                .thenReturn(Optional.of(annualBalance));

        assertThatThrownBy(() -> leaveService.applyLeave(
                "emp@worksy.com",
                new ApplyLeaveRequest(
                        LeaveType.ANNUAL,
                        LocalDate.of(2026, 8, 1),
                        LocalDate.of(2026, 8, 15),
                        "Too long"
                )
        )).isInstanceOf(BadRequestException.class);

        assertThat(annualBalance.getPendingDays()).isEqualTo(3);
    }

    @Test
    void reviewLeave_approveShiftsPendingToUsedAndRejectRestoresAvailable() {
        LeaveRequest request = LeaveRequest.builder()
                .employee(employee)
                .approver(manager)
                .leaveType(LeaveType.ANNUAL)
                .startDate(LocalDate.of(2026, 9, 1))
                .endDate(LocalDate.of(2026, 9, 2))
                .totalDays(2)
                .reason("Break")
                .status(LeaveStatus.PENDING)
                .build();
        request.setId(77L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("mgr@worksy.com")).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findWithDetailsById(77L)).thenReturn(Optional.of(request));
        when(leaveBalanceRepository.findByEmployeeIdAndLeaveTypeAndYear(2L, LeaveType.ANNUAL, 2026))
                .thenReturn(Optional.of(annualBalance));
        when(leaveRequestRepository.save(request)).thenReturn(request);

        LeaveRequestResponse approved = leaveService.reviewLeave(
                77L, "mgr@worksy.com", new ReviewLeaveRequest(LeaveStatus.APPROVED, "Enjoy"));

        assertThat(approved.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(annualBalance.getPendingDays()).isEqualTo(1);
        assertThat(annualBalance.getUsedDays()).isEqualTo(4);
        verify(eventPublisher).publishEvent(any(LeaveReviewedEvent.class));

        request.setStatus(LeaveStatus.PENDING);
        annualBalance.setPendingDays(3);
        annualBalance.setUsedDays(2);

        LeaveRequestResponse rejected = leaveService.reviewLeave(
                77L, "mgr@worksy.com", new ReviewLeaveRequest(LeaveStatus.REJECTED, "Sprint freeze"));

        assertThat(rejected.status()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(annualBalance.getPendingDays()).isEqualTo(1);
        assertThat(annualBalance.getUsedDays()).isEqualTo(2);
    }

    @Test
    void reviewLeave_blocksSelfApprovalWith403() {
        LeaveRequest request = LeaveRequest.builder()
                .employee(employee)
                .approver(employee)
                .leaveType(LeaveType.ANNUAL)
                .startDate(LocalDate.of(2026, 9, 1))
                .endDate(LocalDate.of(2026, 9, 1))
                .totalDays(1)
                .reason("Self")
                .status(LeaveStatus.PENDING)
                .build();
        request.setId(88L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("emp@worksy.com")).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findWithDetailsById(88L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> leaveService.reviewLeave(
                88L, "emp@worksy.com", new ReviewLeaveRequest(LeaveStatus.APPROVED, null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void notificationListenerDispatchesToApproverOrHrFallbackAndApplicant() {
        listener.onLeaveApplied(new LeaveAppliedEvent(
                50L, 2L, "User2 Test", 1L, LeaveType.ANNUAL,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 2), 2
        ));
        verify(notificationService).createNotification(
                eq(1L), eq(2L), eq(NotificationType.LEAVE_REQUESTED), any(), any(), eq("LEAVE_REQUEST"), eq(50L));

        when(employeeRepository.findByRoleNameIgnoreCaseAndStatusIn(eq("HR_MANAGER"), any()))
                .thenReturn(List.of(hrManager));
        listener.onLeaveApplied(new LeaveAppliedEvent(
                51L, 2L, "User2 Test", null, LeaveType.SICK,
                LocalDate.of(2026, 7, 3), LocalDate.of(2026, 7, 3), 1
        ));
        verify(notificationService).createNotification(
                eq(3L), eq(2L), eq(NotificationType.LEAVE_REQUESTED), any(), any(), eq("LEAVE_REQUEST"), eq(51L));

        listener.onLeaveReviewed(new LeaveReviewedEvent(
                50L, 2L, 1L, "Mgr", LeaveStatus.APPROVED, LeaveType.ANNUAL,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 2), "Approved"
        ));
        verify(notificationService).createNotification(
                eq(2L), eq(1L), eq(NotificationType.LEAVE_REVIEWED), any(), any(), eq("LEAVE_REQUEST"), eq(50L));
    }

    private Employee buildEmployee(Long id, String email, String roleName, Department dept, Employee mgr) {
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
                .manager(mgr)
                .build();
        emp.setId(id);
        return emp;
    }
}
