package com.worksy.modules.auth.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.modules.auth.dto.AuthResponse;
import com.worksy.modules.auth.dto.ChangePasswordRequest;
import com.worksy.modules.auth.dto.LoginRequest;
import com.worksy.modules.auth.dto.SetPasswordRequest;
import com.worksy.modules.auth.service.AuthService;
import com.worksy.modules.organization.dto.EmployeeResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for authentication, session lifecycle, and credential management.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<EmployeeResponse>> me(Authentication authentication) {
        EmployeeResponse profile = authService.getCurrentEmployee(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(profile));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader
    ) {
        authService.logout(authorizationHeader);
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully", null));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authService.changePassword(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Password updated successfully", null));
    }

    @PutMapping("/employees/{id}/password")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR_MANAGER')")
    public ResponseEntity<ApiResponse<Void>> setEmployeePassword(
            @PathVariable Long id,
            @Valid @RequestBody SetPasswordRequest request
    ) {
        authService.setEmployeePassword(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Employee password updated successfully", null));
    }
}
