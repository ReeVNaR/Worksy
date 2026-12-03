package com.worksy.modules.messaging.entity;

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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Message sent either to a communication channel ({@code channel != null}) or
 * directly to another employee ({@code recipient != null}).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "messages",
        indexes = {
                @Index(name = "idx_messages_channel_created", columnList = "channel_id, created_at"),
                @Index(name = "idx_messages_dm_pair_created", columnList = "sender_id, recipient_id, created_at"),
                @Index(name = "idx_messages_recipient_read", columnList = "recipient_id, read_at")
        }
)
public class Message extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "sender_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_messages_sender")
    )
    private Employee sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "channel_id",
            foreignKey = @ForeignKey(name = "fk_messages_channel")
    )
    private Channel channel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "recipient_id",
            foreignKey = @ForeignKey(name = "fk_messages_recipient")
    )
    private Employee recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 20)
    private MessageType messageType;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Builder.Default
    @Column(name = "edited", nullable = false)
    private boolean edited = false;

    @Column(name = "read_at")
    private Instant readAt;
}
