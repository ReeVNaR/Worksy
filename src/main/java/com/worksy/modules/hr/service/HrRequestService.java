package com.worksy.modules.hr.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.hr.dto.CreateHrRequest;
import com.worksy.modules.hr.dto.HrRequestResponse;
import com.worksy.modules.hr.dto.ReviewHrRequest;
import com.worksy.modules.hr.entity.HrRequest;
import com.worksy.modules.hr.entity.HrRequestStatus;
import com.worksy.modules.hr.entity.HrRequestType;
import com.worksy.modules.hr.event.HrRequestReviewedEvent;
import com.worksy.modules.hr.event.HrRequestSubmittedEvent;
import com.worksy.modules.hr.repository.HrRequestRepository;
import com.worksy.modules.hr.repository.HrRequestSpecifications;
import com.worksy.modules.organization.entity.Employee;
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
import java.util.UUID;

/**
 * Business service for submitting, reviewing, and cancelling general HR requests.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HrRequestService {

    private final HrRequestRepository hrRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public HrRequestResponse submitRequest(CreateHrRequest request, String currentEmail) {
        Employee applicant = resolveEmployee(currentEmail);

        if (request.startDate() != null && request.endDate() != null
                && request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("End date must be on or after start date");
        }

        HrRequest saved = hrRequestRepository.save(HrRequest.builder()
                .requestNumber(generateRequestNumber())
                .employee(applicant)
                .requestType(request.requestType())
                .status(HrRequestStatus.PENDING)
                .subject(request.subject().trim())
                .details(request.details().trim())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .build());

        eventPublisher.publishEvent(new HrRequestSubmittedEvent(
                saved.getId(),
                saved.getRequestNumber(),
                applicant.getId(),
                fullName(applicant),
                saved.getRequestType(),
                saved.getSubject()
        ));

        return toResponse(saved);
    }

    public PagedResponse<HrRequestResponse> getMyRequests(
            String currentEmail,
            String search,
            HrRequestType requestType,
            HrRequestStatus status,
            Pageable pageable
    ) {
        Employee current = resolveEmployee(currentEmail);
        Page<HrRequest> page = hrRequestRepository.findAll(
                HrRequestSpecifications.withFilters(search, requestType, status, current.getId(), null),
                pageable
        );
        return PagedResponse.from(page.map(this::toResponse));
    }

    public PagedResponse<HrRequestResponse> getHrQueue(
            String currentEmail,
            String search,
            HrRequestType requestType,
            HrRequestStatus status,
            Long employeeId,
            Long reviewerId,
            Pageable pageable
    ) {
        Employee current = resolveEmployee(currentEmail);
        assertHrStaff(current);

        Page<HrRequest> page = hrRequestRepository.findAll(
                HrRequestSpecifications.withFilters(search, requestType, status, employeeId, reviewerId),
                pageable
        );
        return PagedResponse.from(page.map(this::toResponse));
    }

    public HrRequestResponse getRequestById(Long id, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        HrRequest hrRequest = findRequestOrThrow(id);

        if (!isHrStaff(current) && !hrRequest.getEmployee().getId().equals(current.getId())) {
            throw new AccessDeniedException("You are not authorized to view this HR request");
        }
        return toResponse(hrRequest);
    }

    @Transactional
    public HrRequestResponse reviewRequest(Long id, ReviewHrRequest request, String currentEmail) {
        Employee reviewer = resolveEmployee(currentEmail);
        assertHrStaff(reviewer);

        HrRequestStatus decision = request.decision();
        if (decision != HrRequestStatus.IN_REVIEW
                && decision != HrRequestStatus.APPROVED
                && decision != HrRequestStatus.REJECTED) {
            throw new BadRequestException("Review decision must be IN_REVIEW, APPROVED, or REJECTED");
        }

        HrRequest hrRequest = findRequestOrThrow(id);
        if (hrRequest.getEmployee().getId().equals(reviewer.getId())) {
            throw new AccessDeniedException("Employees cannot review their own HR request");
        }

        HrRequestStatus currentStatus = hrRequest.getStatus();
        if (currentStatus == HrRequestStatus.APPROVED
                || currentStatus == HrRequestStatus.REJECTED
                || currentStatus == HrRequestStatus.CANCELLED) {
            throw new ConflictException("HR request is already finalized with status " + currentStatus);
        }
        if (currentStatus == HrRequestStatus.IN_REVIEW && decision == HrRequestStatus.IN_REVIEW) {
            throw new BadRequestException("HR request is already IN_REVIEW");
        }

        hrRequest.setStatus(decision);
        hrRequest.setReviewer(reviewer);
        hrRequest.setReviewerNotes(trimToNull(request.reviewerNotes()));
        if (decision == HrRequestStatus.APPROVED || decision == HrRequestStatus.REJECTED) {
            hrRequest.setReviewedAt(Instant.now());
        }

        HrRequest saved = hrRequestRepository.save(hrRequest);

        if (decision == HrRequestStatus.APPROVED || decision == HrRequestStatus.REJECTED) {
            eventPublisher.publishEvent(new HrRequestReviewedEvent(
                    saved.getId(),
                    saved.getRequestNumber(),
                    saved.getEmployee().getId(),
                    reviewer.getId(),
                    fullName(reviewer),
                    decision,
                    saved.getSubject()
            ));
        }

        return toResponse(saved);
    }

    @Transactional
    public HrRequestResponse cancelRequest(Long id, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        HrRequest hrRequest = findRequestOrThrow(id);

        if (!hrRequest.getEmployee().getId().equals(current.getId())) {
            throw new AccessDeniedException("You can only cancel your own HR requests");
        }
        if (hrRequest.getStatus() != HrRequestStatus.PENDING && hrRequest.getStatus() != HrRequestStatus.IN_REVIEW) {
            throw new ConflictException("Only PENDING or IN_REVIEW HR requests can be cancelled");
        }

        hrRequest.setStatus(HrRequestStatus.CANCELLED);
        HrRequest saved = hrRequestRepository.save(hrRequest);
        return toResponse(saved);
    }

    private void assertHrStaff(Employee employee) {
        if (!isHrStaff(employee)) {
            throw new AccessDeniedException("Only HR_MANAGER or ADMIN can access HR review operations");
        }
    }

    private boolean isHrStaff(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase();
        String role = raw.startsWith("ROLE_") ? raw.substring(5) : raw;
        return "HR_MANAGER".equals(role) || "ADMIN".equals(role);
    }

    private HrRequest findRequestOrThrow(Long id) {
        return hrRequestRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found with id: " + id));
    }

    private Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    private String generateRequestNumber() {
        String candidate;
        do {
            candidate = "HRR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (hrRequestRepository.existsByRequestNumber(candidate));
        return candidate;
    }

    private HrRequestResponse toResponse(HrRequest r) {
        Employee emp = r.getEmployee();
        Employee rev = r.getReviewer();
        return HrRequestResponse.builder()
                .id(r.getId())
                .requestNumber(r.getRequestNumber())
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(fullName(emp))
                .departmentCode(emp.getDepartment() != null ? emp.getDepartment().getCode() : null)
                .reviewerId(rev != null ? rev.getId() : null)
                .reviewerName(rev != null ? fullName(rev) : null)
                .requestType(r.getRequestType())
                .status(r.getStatus())
                .subject(r.getSubject())
                .details(r.getDetails())
                .startDate(r.getStartDate())
                .endDate(r.getEndDate())
                .reviewerNotes(r.getReviewerNotes())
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
