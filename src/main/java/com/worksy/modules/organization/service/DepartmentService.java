package com.worksy.modules.organization.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.organization.dto.DepartmentResponse;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.mapper.OrganizationMapper;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Read service for organizational departments.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final OrganizationMapper organizationMapper;

    public PagedResponse<DepartmentResponse> getDepartments(String search, Pageable pageable) {
        Page<Department> page;
        if (StringUtils.hasText(search)) {
            String term = search.trim();
            page = departmentRepository.findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase(term, term, pageable);
        } else {
            page = departmentRepository.findAll(pageable);
        }
        return PagedResponse.from(page.map(department ->
                organizationMapper.toDepartmentResponse(
                        department,
                        employeeRepository.countByDepartmentId(department.getId())
                )
        ));
    }

    public DepartmentResponse getDepartmentById(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));
        long employeeCount = employeeRepository.countByDepartmentId(department.getId());
        return organizationMapper.toDepartmentResponse(department, employeeCount);
    }
}
