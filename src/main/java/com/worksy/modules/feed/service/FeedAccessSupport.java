package com.worksy.modules.feed.service;

import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Shared principal resolution and ownership/role authorization checks for feed services.
 */
@Component
@RequiredArgsConstructor
public class FeedAccessSupport {

    private final EmployeeRepository employeeRepository;

    public Employee resolveCurrentEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    public boolean isAdmin(Employee employee) {
        String role = normalizedRoleName(employee);
        return "ADMIN".equals(role);
    }

    public boolean canPublishAnnouncements(Employee employee) {
        String role = normalizedRoleName(employee);
        return "ADMIN".equals(role) || "HR_MANAGER".equals(role);
    }

    public void assertOwnerOrAdmin(Long ownerId, Employee currentEmployee, String resourceName) {
        if (!ownerId.equals(currentEmployee.getId()) && !isAdmin(currentEmployee)) {
            throw new AccessDeniedException("You are not authorized to modify this " + resourceName);
        }
    }

    private String normalizedRoleName(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase();
        return raw.startsWith("ROLE_") ? raw.substring(5) : raw;
    }
}
