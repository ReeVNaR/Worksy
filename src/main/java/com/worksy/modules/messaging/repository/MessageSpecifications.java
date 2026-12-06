package com.worksy.modules.messaging.repository;

import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.messaging.entity.MessageType;
import org.springframework.data.jpa.domain.Specification;

/**
 * JPA Criteria specifications for two-party direct message conversations.
 */
public final class MessageSpecifications {

    private MessageSpecifications() {
    }

    public static Specification<Message> directConversation(Long userAId, Long userBId) {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("messageType"), MessageType.DIRECT),
                cb.or(
                        cb.and(
                                cb.equal(root.get("sender").get("id"), userAId),
                                cb.equal(root.get("recipient").get("id"), userBId)
                        ),
                        cb.and(
                                cb.equal(root.get("sender").get("id"), userBId),
                                cb.equal(root.get("recipient").get("id"), userAId)
                        )
                )
        );
    }
}
