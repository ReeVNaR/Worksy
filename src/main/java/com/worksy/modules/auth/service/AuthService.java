package com.worksy.modules.auth.service;

import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.auth.dto.AuthResponse;
import com.worksy.modules.auth.dto.ChangePasswordRequest;
import com.worksy.modules.auth.dto.LoginRequest;
import com.worksy.modules.auth.dto.SetPasswordRequest;
import com.worksy.modules.auth.security.EmployeeUserDetails;
import com.worksy.modules.auth.security.JwtService;
import com.worksy.modules.auth.security.TokenBlacklistService;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.mapper.OrganizationMapper;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Handles employee login, profile lookup, password updates, and JWT revocation on logout.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthenticationManager authenticationManager;
    private final EmployeeRepository employeeRepository;
    private final OrganizationMapper organizationMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        Employee employee = employeeRepository.findWithRoleByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!StringUtils.hasText(employee.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
        );

        EmployeeUserDetails principal = (EmployeeUserDetails) authentication.getPrincipal();
        JwtService.GeneratedToken generated = jwtService.generateToken(principal);

        return AuthResponse.builder()
                .accessToken(generated.token())
                .tokenType("Bearer")
                .expiresIn(generated.expiresInSeconds())
                .employee(organizationMapper.toEmployeeResponse(employee))
                .build();
    }

    public EmployeeResponse getCurrentEmployee(String email) {
        Employee employee = findWithRoleByEmailOrThrow(email);
        return organizationMapper.toEmployeeResponse(employee);
    }

    public void logout(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new BadRequestException("Missing Bearer authorization header");
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        Jwt jwt = jwtService.parseAndValidate(token);
        tokenBlacklistService.revoke(jwt.getId(), jwt.getExpiresAt());
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        Employee employee = findWithRoleByEmailOrThrow(email);
        if (!StringUtils.hasText(employee.getPasswordHash())
                || !passwordEncoder.matches(request.currentPassword(), employee.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), employee.getPasswordHash())) {
            throw new BadRequestException("New password must differ from the current password");
        }
        employee.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        employeeRepository.save(employee);
    }

    @Transactional
    public void setEmployeePassword(Long employeeId, SetPasswordRequest request) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employeeRepository.save(employee);
    }

    private Employee findWithRoleByEmailOrThrow(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with email: " + normalized));
    }
}
