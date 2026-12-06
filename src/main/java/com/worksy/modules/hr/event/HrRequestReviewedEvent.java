package com.worksy.modules.hr.event;

import com.worksy.modules.hr.entity.HrRequestStatus;

/**
 * Domain event published when an HR request is approved or rejected.
 */
public record HrRequestReviewedEvent(
        Long hrRequestId,
        String requestNumber,
        Long applicantId,
        Long reviewerId,
        String reviewerName,
        HrRequestStatus decision,
        String subject
) {
}
