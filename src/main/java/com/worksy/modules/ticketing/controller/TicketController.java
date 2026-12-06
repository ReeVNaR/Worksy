package com.worksy.modules.ticketing.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.ticketing.dto.AssignTicketRequest;
import com.worksy.modules.ticketing.dto.CreateTicketCommentRequest;
import com.worksy.modules.ticketing.dto.CreateTicketRequest;
import com.worksy.modules.ticketing.dto.TicketCommentResponse;
import com.worksy.modules.ticketing.dto.TicketResponse;
import com.worksy.modules.ticketing.dto.UpdateTicketPriorityRequest;
import com.worksy.modules.ticketing.dto.UpdateTicketStatusRequest;
import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketPriority;
import com.worksy.modules.ticketing.entity.TicketStatus;
import com.worksy.modules.ticketing.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * REST endpoints for workplace helpdesk ticket submission, triage, comments, and resolution.
 */
@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @PostMapping
    public ResponseEntity<ApiResponse<TicketResponse>> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            Authentication authentication
    ) {
        TicketResponse created = ticketService.createTicket(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Ticket submitted successfully", created));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PagedResponse<TicketResponse>>> getMyTickets(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) TicketCategory category,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getMyTickets(authentication.getName(), search, status, priority, category, pageable)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<TicketResponse>>> getTicketQueue(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) TicketCategory category,
            @RequestParam(required = false) Long reporterId,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Boolean unassignedOnly,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getTicketQueue(
                authentication.getName(),
                search,
                status,
                priority,
                category,
                reporterId,
                assigneeId,
                departmentId,
                unassignedOnly,
                pageable
        )));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicketById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getTicketById(id, authentication.getName())));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public ResponseEntity<ApiResponse<TicketResponse>> assignTicket(
            @PathVariable Long id,
            @Valid @RequestBody AssignTicketRequest request,
            Authentication authentication
    ) {
        TicketResponse updated = ticketService.assignTicket(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Ticket assigned successfully", updated));
    }

    @PatchMapping("/{id}/priority")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public ResponseEntity<ApiResponse<TicketResponse>> updatePriority(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTicketPriorityRequest request,
            Authentication authentication
    ) {
        TicketResponse updated = ticketService.updatePriority(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Ticket priority updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public ResponseEntity<ApiResponse<TicketResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTicketStatusRequest request,
            Authentication authentication
    ) {
        TicketResponse updated = ticketService.updateStatus(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Ticket status updated successfully", updated));
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<ApiResponse<TicketCommentResponse>> addComment(
            @PathVariable Long id,
            @Valid @RequestBody CreateTicketCommentRequest request,
            Authentication authentication
    ) {
        TicketCommentResponse created = ticketService.addComment(id, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Ticket comment added successfully", created));
    }

    @GetMapping("/{id}/comments")
    public ResponseEntity<ApiResponse<PagedResponse<TicketCommentResponse>>> getComments(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                ticketService.getComments(id, pageable, authentication.getName())));
    }
}
