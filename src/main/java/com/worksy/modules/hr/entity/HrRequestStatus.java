package com.worksy.modules.hr.entity;

/**
 * Approval workflow state of an HR request.
 */
public enum HrRequestStatus {
    PENDING,
    IN_REVIEW,
    APPROVED,
    REJECTED,
    CANCELLED
}
