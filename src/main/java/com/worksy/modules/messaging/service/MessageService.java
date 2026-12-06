package com.worksy.modules.messaging.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.messaging.dto.MessageResponse;
import com.worksy.modules.messaging.dto.SendChannelMessageRequest;
import com.worksy.modules.messaging.dto.SendDirectMessageRequest;
import com.worksy.modules.messaging.dto.UpdateMessageRequest;
import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.messaging.entity.MessageType;
import com.worksy.modules.messaging.event.DirectMessageSentEvent;
import com.worksy.modules.messaging.mapper.MessagingMapper;
import com.worksy.modules.messaging.repository.MessageRepository;
import com.worksy.modules.messaging.repository.MessageSpecifications;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Business service for channel messages, direct messages, read receipts, and edits/deletes.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MessageService {

    private static final int PREVIEW_MAX_LENGTH = 200;

    private final MessageRepository messageRepository;
    private final EmployeeRepository employeeRepository;
    private final ChannelService channelService;
    private final MessagingMapper messagingMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public MessageResponse sendChannelMessage(
            Long channelId,
            SendChannelMessageRequest request,
            String currentEmail
    ) {
        Employee sender = channelService.resolveEmployee(currentEmail);
        Channel channel = channelService.findChannelWithAccess(channelId, sender);
        if (channel.isArchived()) {
            throw new ConflictException("Cannot post messages to an archived channel");
        }

        Message saved = messageRepository.save(Message.builder()
                .sender(sender)
                .channel(channel)
                .messageType(MessageType.CHANNEL)
                .content(request.content().trim())
                .edited(false)
                .build());

        return messagingMapper.toMessageResponse(saved);
    }

    public PagedResponse<MessageResponse> getChannelMessages(
            Long channelId,
            Pageable pageable,
            String currentEmail
    ) {
        Employee current = channelService.resolveEmployee(currentEmail);
        channelService.findChannelWithAccess(channelId, current);
        Page<Message> page = messageRepository.findByChannelId(channelId, pageable);
        return PagedResponse.from(page.map(messagingMapper::toMessageResponse));
    }

    @Transactional
    public MessageResponse sendDirectMessage(SendDirectMessageRequest request, String currentEmail) {
        Employee sender = channelService.resolveEmployee(currentEmail);
        if (sender.getId().equals(request.recipientId())) {
            throw new BadRequestException("Cannot send a direct message to yourself");
        }

        Employee recipient = employeeRepository.findById(request.recipientId())
                .orElseThrow(() -> new ResourceNotFoundException("Recipient not found with id: " + request.recipientId()));

        if (recipient.getStatus() != EmployeeStatus.ACTIVE && recipient.getStatus() != EmployeeStatus.ON_LEAVE) {
            throw new BadRequestException("Cannot send a direct message to an inactive or terminated employee");
        }

        String content = request.content().trim();
        Message saved = messageRepository.save(Message.builder()
                .sender(sender)
                .recipient(recipient)
                .messageType(MessageType.DIRECT)
                .content(content)
                .edited(false)
                .build());

        String preview = content.length() > PREVIEW_MAX_LENGTH
                ? content.substring(0, PREVIEW_MAX_LENGTH - 3) + "..."
                : content;

        eventPublisher.publishEvent(new DirectMessageSentEvent(
                saved.getId(),
                sender.getId(),
                sender.getFirstName() + " " + sender.getLastName(),
                recipient.getId(),
                preview
        ));

        return messagingMapper.toMessageResponse(saved);
    }

    public PagedResponse<MessageResponse> getDirectConversation(
            Long otherEmployeeId,
            Pageable pageable,
            String currentEmail
    ) {
        Employee current = channelService.resolveEmployee(currentEmail);
        if (!employeeRepository.existsById(otherEmployeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + otherEmployeeId);
        }

        Page<Message> page = messageRepository.findAll(
                MessageSpecifications.directConversation(current.getId(), otherEmployeeId),
                pageable
        );
        return PagedResponse.from(page.map(messagingMapper::toMessageResponse));
    }

    public long getUnreadDirectMessageCount(String currentEmail) {
        Employee current = channelService.resolveEmployee(currentEmail);
        return messageRepository.countByRecipientIdAndMessageTypeAndReadAtIsNull(
                current.getId(), MessageType.DIRECT);
    }

    @Transactional
    public MessageResponse markDirectMessageAsRead(Long messageId, String currentEmail) {
        Employee current = channelService.resolveEmployee(currentEmail);
        Message message = findMessageOrThrow(messageId);

        if (message.getMessageType() != MessageType.DIRECT || message.getRecipient() == null) {
            throw new BadRequestException("Only direct messages can be marked as read");
        }
        if (!message.getRecipient().getId().equals(current.getId())) {
            throw new AccessDeniedException("Only the recipient can mark a direct message as read");
        }

        if (message.getReadAt() == null) {
            message.setReadAt(Instant.now());
            message = messageRepository.save(message);
        }
        return messagingMapper.toMessageResponse(message);
    }

    @Transactional
    public MessageResponse updateMessage(Long messageId, UpdateMessageRequest request, String currentEmail) {
        Employee current = channelService.resolveEmployee(currentEmail);
        Message message = findMessageOrThrow(messageId);

        if (!message.getSender().getId().equals(current.getId())) {
            throw new AccessDeniedException("Only the sender can edit this message");
        }

        message.setContent(request.content().trim());
        message.setEdited(true);
        Message saved = messageRepository.save(message);
        return messagingMapper.toMessageResponse(saved);
    }

    @Transactional
    public void deleteMessage(Long messageId, String currentEmail) {
        Employee current = channelService.resolveEmployee(currentEmail);
        Message message = findMessageOrThrow(messageId);

        if (!message.getSender().getId().equals(current.getId()) && !channelService.isAdmin(current)) {
            throw new AccessDeniedException("Only the sender or ADMIN can delete this message");
        }

        messageRepository.delete(message);
    }

    private Message findMessageOrThrow(Long messageId) {
        return messageRepository.findWithDetailsById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found with id: " + messageId));
    }
}
