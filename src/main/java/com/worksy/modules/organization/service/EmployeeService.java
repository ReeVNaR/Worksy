package com.worksy.modules.organization.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.organization.dto.CreateEmployeeRequest;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.dto.UpdateEmployeeRequest;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.mapper.OrganizationMapper;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.organization.repository.EmployeeSpecifications;
import com.worksy.modules.organization.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Business service for managing employee profiles, lifecycle status, search, and filtering.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final OrganizationMapper organizationMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public EmployeeResponse createEmployee(CreateEmployeeRequest request) {
        String employeeCode = request.employeeCode().trim();
        String email = request.email().trim().toLowerCase();

        if (employeeRepository.existsByEmployeeCodeIgnoreCase(employeeCode)) {
            throw new ConflictException("Employee code already exists: " + employeeCode);
        }
        if (employeeRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email already exists: " + email);
        }

        Department department = resolveDepartment(request.departmentId());
        Role role = resolveRole(request.roleId());
        Employee manager = resolveManager(request.managerId());

        Employee employee = Employee.builder()
                .employeeCode(employeeCode)
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .email(email)
                .passwordHash(StringUtils.hasText(request.initialPassword())
                        ? passwordEncoder.encode(request.initialPassword())
                        : null)
                .jobTitle(trimToNull(request.jobTitle()))
                .phone(trimToNull(request.phone()))
                .status(request.status() != null ? request.status() : EmployeeStatus.ACTIVE)
                .hireDate(request.hireDate())
                .department(department)
                .role(role)
                .manager(manager)
                .build();

        Employee saved = employeeRepository.save(employee);
        return organizationMapper.toEmployeeResponse(saved);
    }

    public EmployeeResponse getEmployeeById(Long id) {
        return organizationMapper.toEmployeeResponse(findEmployeeOrThrow(id));
    }

    public PagedResponse<EmployeeResponse> getEmployees(
            String search,
            Long departmentId,
            EmployeeStatus status,
            Pageable pageable
    ) {
        Page<Employee> page = employeeRepository.findAll(
                EmployeeSpecifications.withFilters(search, departmentId, status),
                pageable
        );
        return PagedResponse.from(page.map(organizationMapper::toEmployeeResponse));
    }

    @Transactional
    public EmployeeResponse updateEmployee(Long id, UpdateEmployeeRequest request) {
        Employee employee = findEmployeeOrThrow(id);
        String employeeCode = request.employeeCode().trim();
        String email = request.email().trim().toLowerCase();

        if (request.managerId() != null && request.managerId().equals(id)) {
            throw new BadRequestException("Employee cannot be assigned as their own manager");
        }
        if (employeeRepository.existsByEmployeeCodeIgnoreCaseAndIdNot(employeeCode, id)) {
            throw new ConflictException("Employee code already exists: " + employeeCode);
        }
        if (employeeRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictException("Email already exists: " + email);
        }

        employee.setEmployeeCode(employeeCode);
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(email);
        employee.setJobTitle(trimToNull(request.jobTitle()));
        employee.setPhone(trimToNull(request.phone()));
        if (request.status() != null) {
            employee.setStatus(request.status());
        }
        employee.setHireDate(request.hireDate());
        employee.setDepartment(resolveDepartment(request.departmentId()));
        employee.setRole(resolveRole(request.roleId()));
        employee.setManager(resolveManager(request.managerId()));

        Employee saved = employeeRepository.save(employee);
        return organizationMapper.toEmployeeResponse(saved);
    }

    @Transactional
    public EmployeeResponse updateEmployeeStatus(Long id, EmployeeStatus status) {
        Employee employee = findEmployeeOrThrow(id);
        employee.setStatus(status);
        Employee saved = employeeRepository.save(employee);
        return organizationMapper.toEmployeeResponse(saved);
    }

    @Transactional
    public EmployeeResponse deactivateEmployee(Long id) {
        return updateEmployeeStatus(id, EmployeeStatus.INACTIVE);
    }

    private Employee findEmployeeOrThrow(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
    }

    private Department resolveDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
    }

    private Role resolveRole(Long roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + roleId));
    }

    private Employee resolveManager(Long managerId) {
        if (managerId == null) {
            return null;
        }
        return employeeRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with id: " + managerId));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
