package com.worksy.modules.auth.config;

import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.organization.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Idempotently seeds baseline roles and optionally bootstraps an initial admin account
 * when {@code ADMIN_INITIAL_EMAIL} and {@code ADMIN_INITIAL_PASSWORD} are configured.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthBootstrapRunner implements ApplicationRunner {

    private static final Map<String, String> BASELINE_ROLES = new LinkedHashMap<>();

    static {
        BASELINE_ROLES.put("ADMIN", "System administrator with full workplace access");
        BASELINE_ROLES.put("HR_MANAGER", "Human resources manager for onboarding and HR workflows");
        BASELINE_ROLES.put("DEPT_MANAGER", "Department manager");
        BASELINE_ROLES.put("SUPPORT_AGENT", "Helpdesk support agent for ticket triage and resolution");
        BASELINE_ROLES.put("IT_SUPPORT", "Workplace and IT support agent");
        BASELINE_ROLES.put("EMPLOYEE", "Standard workplace employee");
    }

    private final AuthBootstrapProperties properties;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }

        BASELINE_ROLES.forEach((name, description) -> {
            if (!roleRepository.existsByNameIgnoreCase(name)) {
                roleRepository.save(Role.builder().name(name).description(description).build());
            }
        });

        if (!StringUtils.hasText(properties.getAdminEmail()) || !StringUtils.hasText(properties.getAdminPassword())) {
            return;
        }

        String adminEmail = properties.getAdminEmail().trim().toLowerCase();
        if (employeeRepository.existsByEmailIgnoreCase(adminEmail)) {
            return;
        }

        Department adminDept = departmentRepository.findByCodeIgnoreCase("ADMIN")
                .orElseGet(() -> departmentRepository.save(Department.builder()
                        .name("Administration")
                        .code("ADMIN")
                        .description("Core platform administration")
                        .build()));

        Role adminRole = roleRepository.findByNameIgnoreCase("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role not found after seeding"));

        Employee admin = Employee.builder()
                .employeeCode("ADMIN-001")
                .firstName("System")
                .lastName("Administrator")
                .email(adminEmail)
                .passwordHash(passwordEncoder.encode(properties.getAdminPassword()))
                .jobTitle("System Administrator")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.now())
                .department(adminDept)
                .role(adminRole)
                .build();

        employeeRepository.save(admin);
        log.info("Bootstrapped initial ADMIN employee for {}", adminEmail);
    }
}
