package com.worksy.modules.hr.event;

import com.worksy.modules.hr.entity.HrRequestType;

/**
 * Domain event published when an employee submits an HR request.
 */
public record HrRequestSubmittedEvent(
        Long hrRequestId,
        String requestNumber,
        Long applicantId,
        String applicantName,
        HrRequestType requestType,
        String subject
) {
}
