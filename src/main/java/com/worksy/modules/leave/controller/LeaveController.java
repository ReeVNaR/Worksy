package com.worksy.modules.leave.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.leave.dto.ApplyLeaveRequest;
import com.worksy.modules.leave.dto.LeaveBalanceResponse;
import com.worksy.modules.leave.dto.LeaveRequestResponse;
import com.worksy.modules.leave.dto.ReviewLeaveRequest;
import com.worksy.modules.leave.entity.LeaveStatus;
import com.worksy.modules.leave.service.LeaveService;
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

import java.util.List;

/**
 * REST endpoints for employee leave balances, applications, approvals, and cancellations.
 */
@RestController
@RequestMapping("/api/v1/leaves")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService leaveService;

    @GetMapping("/balances/me")
    public ResponseEntity<ApiResponse<List<LeaveBalanceResponse>>> getMyBalances(
            @RequestParam(required = false) Integer year,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                leaveService.getMyBalances(authentication.getName(), year)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> applyLeave(
            @Valid @RequestBody ApplyLeaveRequest request,
            Authentication authentication
    ) {
        LeaveRequestResponse created = leaveService.applyLeave(authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Leave request submitted successfully", created));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PagedResponse<LeaveRequestResponse>>> getMyLeaves(
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) Integer year,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                leaveService.getMyLeaveRequests(authentication.getName(), status, year, pageable)));
    }

    @GetMapping("/pending-approvals")
    public ResponseEntity<ApiResponse<PagedResponse<LeaveRequestResponse>>> getPendingApprovals(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                leaveService.getPendingApprovals(authentication.getName(), pageable)));
    }

    @PatchMapping("/{id}/review")
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> reviewLeave(
            @PathVariable Long id,
            @Valid @RequestBody ReviewLeaveRequest request,
            Authentication authentication
    ) {
        LeaveRequestResponse reviewed = leaveService.reviewLeave(id, authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Leave request reviewed successfully", reviewed));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> cancelLeave(
            @PathVariable Long id,
            Authentication authentication
    ) {
        LeaveRequestResponse cancelled = leaveService.cancelLeave(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Leave request cancelled successfully", cancelled));
    }
}
