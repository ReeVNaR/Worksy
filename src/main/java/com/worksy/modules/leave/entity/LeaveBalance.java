package com.worksy.modules.leave.entity;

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

/**
 * Annual leave quota and reservation balances per employee, leave type, and calendar year.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "leave_balances",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_balance_emp_type_year", columnNames = {"employee_id", "leave_type", "year"})
        },
        indexes = {
                @Index(name = "idx_leave_balances_employee_year", columnList = "employee_id, year")
        }
)
public class LeaveBalance extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "employee_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_leave_balances_employee")
    )
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false, length = 20)
    private LeaveType leaveType;

    @Column(name = "year", nullable = false)
    private int year;

    @Builder.Default
    @Column(name = "allocated_days", nullable = false)
    private int allocatedDays = 0;

    @Builder.Default
    @Column(name = "used_days", nullable = false)
    private int usedDays = 0;

    @Builder.Default
    @Column(name = "pending_days", nullable = false)
    private int pendingDays = 0;

    public int getRemainingDays() {
        return allocatedDays - usedDays - pendingDays;
    }
}
