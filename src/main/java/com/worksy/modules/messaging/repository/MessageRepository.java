package com.worksy.modules.messaging.repository;

import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.messaging.entity.MessageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long>, JpaSpecificationExecutor<Message> {

    @EntityGraph(attributePaths = {"sender", "channel", "recipient"})
    Optional<Message> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"sender"})
    Page<Message> findByChannelId(Long channelId, Pageable pageable);

    long countByRecipientIdAndMessageTypeAndReadAtIsNull(Long recipientId, MessageType messageType);
}
