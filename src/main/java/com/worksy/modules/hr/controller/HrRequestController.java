package com.worksy.modules.hr.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.hr.dto.CreateHrRequest;
import com.worksy.modules.hr.dto.HrRequestResponse;
import com.worksy.modules.hr.dto.ReviewHrRequest;
import com.worksy.modules.hr.entity.HrRequestStatus;
import com.worksy.modules.hr.entity.HrRequestType;
import com.worksy.modules.hr.service.HrRequestService;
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
 * REST endpoints for submitting, tracking, reviewing, and cancelling HR requests.
 */
@RestController
@RequestMapping("/api/v1/hr-requests")
@RequiredArgsConstructor
public class HrRequestController {

    private final HrRequestService hrRequestService;

    @PostMapping
    public ResponseEntity<ApiResponse<HrRequestResponse>> submitRequest(
            @Valid @RequestBody CreateHrRequest request,
            Authentication authentication
    ) {
        HrRequestResponse created = hrRequestService.submitRequest(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("HR request submitted successfully", created));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PagedResponse<HrRequestResponse>>> getMyRequests(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) HrRequestType requestType,
            @RequestParam(required = false) HrRequestStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                hrRequestService.getMyRequests(authentication.getName(), search, requestType, status, pageable)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('HR_MANAGER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<HrRequestResponse>>> getHrQueue(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) HrRequestType requestType,
            @RequestParam(required = false) HrRequestStatus status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long reviewerId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(hrRequestService.getHrQueue(
                authentication.getName(), search, requestType, status, employeeId, reviewerId, pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HrRequestResponse>> getRequestById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(hrRequestService.getRequestById(id, authentication.getName())));
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('HR_MANAGER', 'ADMIN')")
    public ResponseEntity<ApiResponse<HrRequestResponse>> reviewRequest(
            @PathVariable Long id,
            @Valid @RequestBody ReviewHrRequest request,
            Authentication authentication
    ) {
        HrRequestResponse updated = hrRequestService.reviewRequest(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("HR request reviewed successfully", updated));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<HrRequestResponse>> cancelRequest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        HrRequestResponse cancelled = hrRequestService.cancelRequest(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("HR request cancelled successfully", cancelled));
    }
}
