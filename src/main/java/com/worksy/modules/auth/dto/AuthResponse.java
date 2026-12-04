package com.worksy.modules.auth.dto;

import com.worksy.modules.organization.dto.EmployeeResponse;
import lombok.Builder;

/**
 * Login response carrying the JWT access token and authenticated employee profile.
 */
@Builder
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        EmployeeResponse employee
) {
}
