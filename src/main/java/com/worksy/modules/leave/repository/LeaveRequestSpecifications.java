package com.worksy.modules.leave.repository;

import com.worksy.modules.leave.entity.LeaveRequest;
import com.worksy.modules.leave.entity.LeaveStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

/**
 * JPA Criteria specifications for querying employee leave requests and approval queues.
 */
public final class LeaveRequestSpecifications {

    private LeaveRequestSpecifications() {
    }

    public static Specification<LeaveRequest> forEmployee(Long employeeId, LeaveStatus status, Integer year) {
        Specification<LeaveRequest> spec = (root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId);

        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }

        if (year != null) {
            LocalDate yearStart = LocalDate.of(year, 1, 1);
            LocalDate yearEnd = LocalDate.of(year, 12, 31);
            spec = spec.and((root, query, cb) -> cb.and(
                    cb.greaterThanOrEqualTo(root.get("startDate"), yearStart),
                    cb.lessThanOrEqualTo(root.get("startDate"), yearEnd)
            ));
        }

        return spec;
    }

    public static Specification<LeaveRequest> forPendingApprovals(
            Long currentEmployeeId,
            boolean isHrOrAdmin,
            boolean isDeptManager,
            Long departmentId
    ) {
        Specification<LeaveRequest> spec = (root, query, cb) -> cb.equal(root.get("status"), LeaveStatus.PENDING);
        spec = spec.and((root, query, cb) -> cb.notEqual(root.get("employee").get("id"), currentEmployeeId));

        if (isHrOrAdmin) {
            return spec;
        }

        if (isDeptManager && departmentId != null) {
            return spec.and((root, query, cb) -> cb.or(
                    cb.equal(root.get("approver").get("id"), currentEmployeeId),
                    cb.equal(root.get("employee").get("department").get("id"), departmentId)
            ));
        }

        return spec.and((root, query, cb) -> cb.equal(root.get("approver").get("id"), currentEmployeeId));
    }
}
