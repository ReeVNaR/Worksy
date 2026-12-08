package com.worksy.modules.organization.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only REST endpoint for listing available employee roles.
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleRepository roleRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeResponse.RoleSummary>>> getRoles() {
        List<EmployeeResponse.RoleSummary> roles = roleRepository.findAll(Sort.by("id")).stream()
                .map(role -> EmployeeResponse.RoleSummary.builder()
                        .id(role.getId())
                        .name(role.getName())
                        .build())
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(roles));
    }
}
