package com.worksy.modules.leave.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.leave.dto.ApplyLeaveRequest;
import com.worksy.modules.leave.dto.LeaveBalanceResponse;
import com.worksy.modules.leave.dto.LeaveRequestResponse;
import com.worksy.modules.leave.dto.ReviewLeaveRequest;
import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveRequest;
import com.worksy.modules.leave.entity.LeaveStatus;
import com.worksy.modules.leave.event.LeaveAppliedEvent;
import com.worksy.modules.leave.event.LeaveReviewedEvent;
import com.worksy.modules.leave.repository.LeaveBalanceRepository;
import com.worksy.modules.leave.repository.LeaveRequestRepository;
import com.worksy.modules.leave.repository.LeaveRequestSpecifications;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Business service for leave balances, overlap validation, leave applications, approvals, and cancellations.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveService {

    private static final List<LeaveStatus> OVERLAPPING_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final ApplicationEventPublisher eventPublisher;

    public List<LeaveBalanceResponse> getMyBalances(String currentEmail, Integer year) {
        Employee employee = resolveEmployee(currentEmail);
        int targetYear = year != null ? year : LocalDate.now().getYear();
        return leaveBalanceRepository.findByEmployeeIdAndYearOrderByLeaveTypeAsc(employee.getId(), targetYear)
                .stream()
                .map(this::toBalanceResponse)
                .toList();
    }

    @Transactional
    public LeaveRequestResponse applyLeave(String currentEmail, ApplyLeaveRequest request) {
        Employee applicant = resolveEmployee(currentEmail);
        LocalDate startDate = request.startDate();
        LocalDate endDate = request.endDate();

        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date must be on or after start date");
        }
        if (startDate.getYear() != endDate.getYear()) {
            throw new BadRequestException("Leave requests cannot span across calendar years");
        }

        int totalDays = (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;

        if (leaveRequestRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                applicant.getId(), OVERLAPPING_STATUSES, endDate, startDate)) {
            throw new ConflictException("Leave request overlaps with an existing pending or approved request");
        }

        LeaveBalance balance = leaveBalanceRepository
                .findByEmployeeIdAndLeaveTypeAndYear(applicant.getId(), request.leaveType(), startDate.getYear())
                .orElseThrow(() -> new BadRequestException(
                        "Insufficient leave balance: no allocation for " + request.leaveType()
                                + " in " + startDate.getYear()));

        if (balance.getRemainingDays() < totalDays) {
            throw new BadRequestException(String.format(
                    "Insufficient %s leave balance: requested %d day(s), remaining %d day(s)",
                    request.leaveType(), totalDays, balance.getRemainingDays()));
        }

        balance.setPendingDays(balance.getPendingDays() + totalDays);
        leaveBalanceRepository.save(balance);

        Employee approver = resolveApprover(applicant);
        LeaveRequest saved = leaveRequestRepository.save(LeaveRequest.builder()
                .employee(applicant)
                .approver(approver)
                .leaveType(request.leaveType())
                .startDate(startDate)
                .endDate(endDate)
                .totalDays(totalDays)
                .reason(request.reason().trim())
                .status(LeaveStatus.PENDING)
                .build());

        eventPublisher.publishEvent(new LeaveAppliedEvent(
                saved.getId(),
                applicant.getId(),
                fullName(applicant),
                approver != null ? approver.getId() : null,
                saved.getLeaveType(),
                saved.getStartDate(),
                saved.getEndDate(),
                saved.getTotalDays()
        ));

        return toRequestResponse(saved);
    }

    public PagedResponse<LeaveRequestResponse> getMyLeaveRequests(
            String currentEmail,
            LeaveStatus status,
            Integer year,
            Pageable pageable
    ) {
        Employee applicant = resolveEmployee(currentEmail);
        Page<LeaveRequest> page = leaveRequestRepository.findAll(
                LeaveRequestSpecifications.forEmployee(applicant.getId(), status, year),
                pageable
        );
        return PagedResponse.from(page.map(this::toRequestResponse));
    }

    public PagedResponse<LeaveRequestResponse> getPendingApprovals(String currentEmail, Pageable pageable) {
        Employee current = resolveEmployee(currentEmail);
        boolean hrOrAdmin = isHrOrAdmin(current);
        boolean deptManager = isDeptManager(current);
        Long departmentId = current.getDepartment() != null ? current.getDepartment().getId() : null;

        Page<LeaveRequest> page = leaveRequestRepository.findAll(
                LeaveRequestSpecifications.forPendingApprovals(current.getId(), hrOrAdmin, deptManager, departmentId),
                pageable
        );
        return PagedResponse.from(page.map(this::toRequestResponse));
    }

    @Transactional
    public LeaveRequestResponse reviewLeave(Long leaveId, String currentEmail, ReviewLeaveRequest request) {
        if (request.decision() != LeaveStatus.APPROVED && request.decision() != LeaveStatus.REJECTED) {
            throw new BadRequestException("Review decision must be APPROVED or REJECTED");
        }

        Employee reviewer = resolveEmployee(currentEmail);
        LeaveRequest leaveRequest = leaveRequestRepository.findWithDetailsById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + leaveId));

        Employee applicant = leaveRequest.getEmployee();
        if (applicant.getId().equals(reviewer.getId())) {
            throw new AccessDeniedException("Employees cannot review their own leave request");
        }

        assertCanReview(leaveRequest, reviewer);

        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new ConflictException("Leave request has already been processed with status " + leaveRequest.getStatus());
        }

        LeaveBalance balance = leaveBalanceRepository
                .findByEmployeeIdAndLeaveTypeAndYear(
                        applicant.getId(), leaveRequest.getLeaveType(), leaveRequest.getStartDate().getYear())
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance record not found for request " + leaveId));

        int days = leaveRequest.getTotalDays();
        balance.setPendingDays(Math.max(0, balance.getPendingDays() - days));
        if (request.decision() == LeaveStatus.APPROVED) {
            balance.setUsedDays(balance.getUsedDays() + days);
        }
        leaveBalanceRepository.save(balance);

        leaveRequest.setStatus(request.decision());
        leaveRequest.setApprover(reviewer);
        leaveRequest.setReviewerComment(trimToNull(request.reviewerComment()));
        leaveRequest.setReviewedAt(Instant.now());
        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        eventPublisher.publishEvent(new LeaveReviewedEvent(
                saved.getId(),
                applicant.getId(),
                reviewer.getId(),
                fullName(reviewer),
                saved.getStatus(),
                saved.getLeaveType(),
                saved.getStartDate(),
                saved.getEndDate(),
                saved.getReviewerComment()
        ));

        return toRequestResponse(saved);
    }

    @Transactional
    public LeaveRequestResponse cancelLeave(Long leaveId, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        LeaveRequest leaveRequest = leaveRequestRepository.findWithDetailsById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + leaveId));

        if (!leaveRequest.getEmployee().getId().equals(current.getId())) {
            throw new AccessDeniedException("You can only cancel your own leave requests");
        }
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new ConflictException("Only PENDING leave requests can be cancelled");
        }

        LeaveBalance balance = leaveBalanceRepository
                .findByEmployeeIdAndLeaveTypeAndYear(
                        current.getId(), leaveRequest.getLeaveType(), leaveRequest.getStartDate().getYear())
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance record not found for request " + leaveId));

        balance.setPendingDays(Math.max(0, balance.getPendingDays() - leaveRequest.getTotalDays()));
        leaveBalanceRepository.save(balance);

        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        return toRequestResponse(saved);
    }

    private void assertCanReview(LeaveRequest leaveRequest, Employee reviewer) {
        if (isHrOrAdmin(reviewer)) {
            return;
        }
        Employee applicant = leaveRequest.getEmployee();
        boolean isAssignedApprover = leaveRequest.getApprover() != null
                && leaveRequest.getApprover().getId().equals(reviewer.getId());
        boolean isDirectManager = applicant.getManager() != null
                && applicant.getManager().getId().equals(reviewer.getId());
        boolean isSameDeptManager = isDeptManager(reviewer)
                && reviewer.getDepartment() != null
                && applicant.getDepartment() != null
                && reviewer.getDepartment().getId().equals(applicant.getDepartment().getId());

        if (!isAssignedApprover && !isDirectManager && !isSameDeptManager) {
            throw new AccessDeniedException("You are not authorized to review this leave request");
        }
    }

    private Employee resolveApprover(Employee applicant) {
        if (applicant.getManager() != null) {
            return applicant.getManager();
        }
        return employeeRepository
                .findByRoleNameIgnoreCaseAndStatusIn("HR_MANAGER", List.of(EmployeeStatus.ACTIVE, EmployeeStatus.ON_LEAVE))
                .stream()
                .filter(hr -> !hr.getId().equals(applicant.getId()))
                .findFirst()
                .orElse(null);
    }

    private Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    private boolean isHrOrAdmin(Employee employee) {
        String role = normalizedRoleName(employee);
        return "ADMIN".equals(role) || "HR_MANAGER".equals(role);
    }

    private boolean isDeptManager(Employee employee) {
        String role = normalizedRoleName(employee);
        return "DEPT_MANAGER".equals(role) || "MANAGER".equals(role);
    }

    private String normalizedRoleName(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase();
        return raw.startsWith("ROLE_") ? raw.substring(5) : raw;
    }

    private LeaveBalanceResponse toBalanceResponse(LeaveBalance b) {
        return LeaveBalanceResponse.builder()
                .id(b.getId())
                .leaveType(b.getLeaveType())
                .year(b.getYear())
                .allocatedDays(b.getAllocatedDays())
                .usedDays(b.getUsedDays())
                .pendingDays(b.getPendingDays())
                .remainingDays(b.getRemainingDays())
                .build();
    }

    private LeaveRequestResponse toRequestResponse(LeaveRequest r) {
        Employee emp = r.getEmployee();
        Employee approver = r.getApprover();
        return LeaveRequestResponse.builder()
                .id(r.getId())
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(fullName(emp))
                .approverId(approver != null ? approver.getId() : null)
                .approverName(approver != null ? fullName(approver) : null)
                .leaveType(r.getLeaveType())
                .startDate(r.getStartDate())
                .endDate(r.getEndDate())
                .totalDays(r.getTotalDays())
                .reason(r.getReason())
                .status(r.getStatus())
                .reviewerComment(r.getReviewerComment())
                .reviewedAt(r.getReviewedAt())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }

    private String fullName(Employee employee) {
        return employee.getFirstName() + " " + employee.getLastName();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
