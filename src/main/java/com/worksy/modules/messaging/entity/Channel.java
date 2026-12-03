package com.worksy.modules.messaging.entity;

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

/**
 * Communication channel, optionally associated with a specific department.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "channels",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_channels_slug", columnNames = "slug")
        },
        indexes = {
                @Index(name = "idx_channels_department_id", columnList = "department_id"),
                @Index(name = "idx_channels_created_by_id", columnList = "created_by_id")
        }
)
public class Channel extends BaseEntity {

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "slug", nullable = false, length = 100)
    private String slug;

    @Column(name = "description", length = 500)
    private String description;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "channel_type", nullable = false, length = 20)
    private ChannelType channelType = ChannelType.PUBLIC;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "department_id",
            foreignKey = @ForeignKey(name = "fk_channels_department")
    )
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "created_by_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_channels_created_by")
    )
    private Employee createdBy;

    @Builder.Default
    @Column(name = "archived", nullable = false)
    private boolean archived = false;
}
