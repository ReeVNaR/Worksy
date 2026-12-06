package com.worksy.modules.messaging.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.messaging.dto.MessageResponse;
import com.worksy.modules.messaging.dto.SendDirectMessageRequest;
import com.worksy.modules.messaging.dto.UpdateMessageRequest;
import com.worksy.modules.messaging.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST endpoints for direct messages, read receipts, and message edits/deletes.
 */
@RestController
@RequestMapping("/api/v1/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @PostMapping("/direct")
    public ResponseEntity<ApiResponse<MessageResponse>> sendDirectMessage(
            @Valid @RequestBody SendDirectMessageRequest request,
            Authentication authentication
    ) {
        MessageResponse sent = messageService.sendDirectMessage(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Direct message sent successfully", sent));
    }

    @GetMapping("/direct/{employeeId}")
    public ResponseEntity<ApiResponse<PagedResponse<MessageResponse>>> getDirectConversation(
            @PathVariable Long employeeId,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                messageService.getDirectConversation(employeeId, pageable, authentication.getName())));
    }

    @GetMapping("/direct/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getUnreadDirectCount(Authentication authentication) {
        long count = messageService.getUnreadDirectMessageCount(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(Map.of("unreadCount", count)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<MessageResponse>> markAsRead(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Message marked as read",
                messageService.markDirectMessageAsRead(id, authentication.getName())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<MessageResponse>> updateMessage(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMessageRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Message updated successfully",
                messageService.updateMessage(id, request, authentication.getName())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteMessage(
            @PathVariable Long id,
            Authentication authentication
    ) {
        messageService.deleteMessage(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Message deleted successfully", null));
    }
}
