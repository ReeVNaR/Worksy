package com.worksy.modules.organization.mapper;

import com.worksy.modules.organization.dto.DepartmentResponse;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import org.springframework.stereotype.Component;

/**
 * Maps organization JPA entities to REST response DTOs.
 */
@Component
public class OrganizationMapper {

    public EmployeeResponse toEmployeeResponse(Employee employee) {
        Department department = employee.getDepartment();
        return EmployeeResponse.builder()
                .id(employee.getId())
                .employeeCode(employee.getEmployeeCode())
                .firstName(employee.getFirstName())
                .lastName(employee.getLastName())
                .email(employee.getEmail())
                .jobTitle(employee.getJobTitle())
                .phone(employee.getPhone())
                .status(employee.getStatus())
                .hireDate(employee.getHireDate())
                .department(EmployeeResponse.DepartmentSummary.builder()
                        .id(department.getId())
                        .name(department.getName())
                        .code(department.getCode())
                        .build())
                .role(EmployeeResponse.RoleSummary.builder()
                        .id(employee.getRole().getId())
                        .name(employee.getRole().getName())
                        .build())
                .manager(toManagerSummary(employee.getManager()))
                .createdAt(employee.getCreatedAt())
                .updatedAt(employee.getUpdatedAt())
                .build();
    }

    public DepartmentResponse toDepartmentResponse(Department department, long employeeCount) {
        return DepartmentResponse.builder()
                .id(department.getId())
                .name(department.getName())
                .code(department.getCode())
                .description(department.getDescription())
                .manager(toManagerSummary(department.getManager()))
                .employeeCount(employeeCount)
                .createdAt(department.getCreatedAt())
                .updatedAt(department.getUpdatedAt())
                .build();
    }

    private EmployeeResponse.ManagerSummary toManagerSummary(Employee manager) {
        if (manager == null) {
            return null;
        }
        return EmployeeResponse.ManagerSummary.builder()
                .id(manager.getId())
                .employeeCode(manager.getEmployeeCode())
                .fullName(manager.getFirstName() + " " + manager.getLastName())
                .build();
    }
}
