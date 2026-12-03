package com.worksy.modules.hr.entity;

import com.worksy.common.entity.BaseEntity;
import com.worksy.modules.organization.entity.Employee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * HR request submitted by an employee for review and approval.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "hr_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hr_requests_request_number", columnNames = "request_number")
        },
        indexes = {
                @Index(name = "idx_hr_requests_employee_status", columnList = "employee_id, status"),
                @Index(name = "idx_hr_requests_reviewer_id", columnList = "reviewer_id"),
                @Index(name = "idx_hr_requests_type_status", columnList = "request_type, status")
        }
)
public class HrRequest extends BaseEntity {

    @Column(name = "request_number", nullable = false, length = 30)
    private String requestNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "employee_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_hr_requests_employee")
    )
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "reviewer_id",
            foreignKey = @ForeignKey(name = "fk_hr_requests_reviewer")
    )
    private Employee reviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 30)
    private HrRequestType requestType;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private HrRequestStatus status = HrRequestStatus.PENDING;

    @Column(name = "subject", nullable = false, length = 200)
    private String subject;

    @Column(name = "details", nullable = false, columnDefinition = "TEXT")
    private String details;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "reviewer_notes", columnDefinition = "TEXT")
    private String reviewerNotes;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
