package com.worksy.modules.ticketing.entity;

import com.worksy.common.entity.BaseEntity;
import com.worksy.modules.organization.entity.Department;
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

/**
 * Workplace issue ticket reported by an employee and optionally assigned for resolution.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "tickets",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_tickets_ticket_number", columnNames = "ticket_number")
        },
        indexes = {
                @Index(name = "idx_tickets_status_priority", columnList = "status, priority"),
                @Index(name = "idx_tickets_reporter_id", columnList = "reporter_id"),
                @Index(name = "idx_tickets_assignee_id", columnList = "assignee_id"),
                @Index(name = "idx_tickets_department_id", columnList = "department_id")
        }
)
public class Ticket extends BaseEntity {

    @Column(name = "ticket_number", nullable = false, length = 30)
    private String ticketNumber;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TicketStatus status = TicketStatus.OPEN;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private TicketPriority priority = TicketPriority.MEDIUM;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private TicketCategory category = TicketCategory.OTHER;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "reporter_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_tickets_reporter")
    )
    private Employee reporter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "assignee_id",
            foreignKey = @ForeignKey(name = "fk_tickets_assignee")
    )
    private Employee assignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "department_id",
            foreignKey = @ForeignKey(name = "fk_tickets_department")
    )
    private Department department;

    @Column(name = "resolved_at")
    private Instant resolvedAt;
}
