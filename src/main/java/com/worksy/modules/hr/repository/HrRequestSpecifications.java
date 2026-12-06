package com.worksy.modules.hr.repository;

import com.worksy.modules.hr.entity.HrRequest;
import com.worksy.modules.hr.entity.HrRequestStatus;
import com.worksy.modules.hr.entity.HrRequestType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * JPA Criteria specifications for filtering employee and HR review queues.
 */
public final class HrRequestSpecifications {

    private HrRequestSpecifications() {
    }

    public static Specification<HrRequest> withFilters(
            String search,
            HrRequestType requestType,
            HrRequestStatus status,
            Long employeeId,
            Long reviewerId
    ) {
        Specification<HrRequest> spec = (root, query, cb) -> cb.conjunction();

        if (StringUtils.hasText(search)) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("requestNumber")), pattern),
                    cb.like(cb.lower(root.get("subject")), pattern),
                    cb.like(cb.lower(root.get("details")), pattern)
            ));
        }

        if (requestType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("requestType"), requestType));
        }

        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }

        if (employeeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId));
        }

        if (reviewerId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("reviewer").get("id"), reviewerId));
        }

        return spec;
    }
}
