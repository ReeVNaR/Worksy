package com.worksy.modules.auth.security;

import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads employee credentials, role, and lifecycle status for authentication and JWT verification.
 */
@Service
@RequiredArgsConstructor
public class EmployeeUserDetailsService implements UserDetailsService {

    private final EmployeeRepository employeeRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String normalized = email.trim().toLowerCase();
        Employee employee = employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new UsernameNotFoundException("Employee not found: " + normalized));
        return new EmployeeUserDetails(employee);
    }
}
