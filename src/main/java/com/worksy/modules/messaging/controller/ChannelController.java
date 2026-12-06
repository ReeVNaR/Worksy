package com.worksy.modules.messaging.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.messaging.dto.ChannelResponse;
import com.worksy.modules.messaging.dto.CreateChannelRequest;
import com.worksy.modules.messaging.dto.MessageResponse;
import com.worksy.modules.messaging.dto.SendChannelMessageRequest;
import com.worksy.modules.messaging.entity.ChannelType;
import com.worksy.modules.messaging.service.ChannelService;
import com.worksy.modules.messaging.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for communication channels and channel message timelines.
 */
@RestController
@RequestMapping("/api/v1/channels")
@RequiredArgsConstructor
public class ChannelController {

    private final ChannelService channelService;
    private final MessageService messageService;

    @PostMapping
    public ResponseEntity<ApiResponse<ChannelResponse>> createChannel(
            @Valid @RequestBody CreateChannelRequest request,
            Authentication authentication
    ) {
        ChannelResponse created = channelService.createChannel(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Channel created successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<ChannelResponse>>> getChannels(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ChannelType channelType,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Boolean archived,
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(channelService.getVisibleChannels(
                authentication.getName(), search, channelType, departmentId, archived, pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ChannelResponse>> getChannelById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(channelService.getChannelById(id, authentication.getName())));
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<ChannelResponse>> archiveChannel(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Channel archived successfully",
                channelService.archiveChannel(id, authentication.getName())));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<MessageResponse>> sendMessage(
            @PathVariable Long id,
            @Valid @RequestBody SendChannelMessageRequest request,
            Authentication authentication
    ) {
        MessageResponse sent = messageService.sendChannelMessage(id, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message sent successfully", sent));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<PagedResponse<MessageResponse>>> getMessages(
            @PathVariable Long id,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                messageService.getChannelMessages(id, pageable, authentication.getName())));
    }
}
