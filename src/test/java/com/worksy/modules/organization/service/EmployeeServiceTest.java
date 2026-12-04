package com.worksy.modules.organization.service;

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
import com.worksy.modules.organization.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private RoleRepository roleRepository;

    private EmployeeService employeeService;

    private Department engineering;
    private Role developerRole;

    @BeforeEach
    void setUp() {
        employeeService = new EmployeeService(
                employeeRepository,
                departmentRepository,
                roleRepository,
                new OrganizationMapper(),
                new BCryptPasswordEncoder()
        );
        engineering = Department.builder().name("Engineering").code("ENG").build();
        engineering.setId(1L);
        developerRole = Role.builder().name("EMPLOYEE").build();
        developerRole.setId(2L);
    }

    @Test
    void createEmployee_succeedsAndNormalizesFields() {
        CreateEmployeeRequest request = new CreateEmployeeRequest(
                " EMP-101 ",
                " Ava ",
                " Patel ",
                " Ava.Patel@Worksy.com ",
                " Backend Engineer ",
                " +1-555-0101 ",
                null,
                LocalDate.of(2025, 3, 1),
                1L,
                2L,
                null
        );

        when(employeeRepository.existsByEmployeeCodeIgnoreCase("EMP-101")).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("ava.patel@worksy.com")).thenReturn(false);
        when(departmentRepository.findById(1L)).thenReturn(Optional.of(engineering));
        when(roleRepository.findById(2L)).thenReturn(Optional.of(developerRole));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        EmployeeResponse response = employeeService.createEmployee(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.employeeCode()).isEqualTo("EMP-101");
        assertThat(response.email()).isEqualTo("ava.patel@worksy.com");
        assertThat(response.status()).isEqualTo(EmployeeStatus.ACTIVE);
        assertThat(response.department().code()).isEqualTo("ENG");
        assertThat(response.role().name()).isEqualTo("EMPLOYEE");
    }

    @Test
    void createEmployee_throwsConflictOnDuplicateEmployeeCode() {
        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "EMP-101", "Ava", "Patel", "ava@worksy.com",
                null, null, null, LocalDate.of(2025, 3, 1), 1L, 2L, null
        );
        when(employeeRepository.existsByEmployeeCodeIgnoreCase("EMP-101")).thenReturn(true);

        assertThatThrownBy(() -> employeeService.createEmployee(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Employee code already exists");
    }

    @Test
    void createEmployee_throwsConflictOnDuplicateEmail() {
        CreateEmployeeRequest request = new CreateEmployeeRequest(
                "EMP-102", "Ava", "Patel", "ava@worksy.com",
                null, null, null, LocalDate.of(2025, 3, 1), 1L, 2L, null
        );
        when(employeeRepository.existsByEmployeeCodeIgnoreCase("EMP-102")).thenReturn(false);
        when(employeeRepository.existsByEmailIgnoreCase("ava@worksy.com")).thenReturn(true);

        assertThatThrownBy(() -> employeeService.createEmployee(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email already exists");
    }

    @Test
    void getEmployeeById_throwsResourceNotFoundWhenMissing() {
        when(employeeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.getEmployeeById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateEmployee_throwsBadRequestWhenAssignedAsOwnManager() {
        Employee existing = Employee.builder()
                .employeeCode("EMP-101")
                .firstName("Ava")
                .lastName("Patel")
                .email("ava@worksy.com")
                .hireDate(LocalDate.of(2025, 3, 1))
                .department(engineering)
                .role(developerRole)
                .build();
        existing.setId(5L);

        when(employeeRepository.findById(5L)).thenReturn(Optional.of(existing));

        UpdateEmployeeRequest request = new UpdateEmployeeRequest(
                "EMP-101", "Ava", "Patel", "ava@worksy.com",
                null, null, EmployeeStatus.ACTIVE, LocalDate.of(2025, 3, 1), 1L, 2L, 5L
        );

        assertThatThrownBy(() -> employeeService.updateEmployee(5L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("own manager");
    }

    @Test
    void deactivateEmployee_setsStatusToInactive() {
        Employee existing = Employee.builder()
                .employeeCode("EMP-101")
                .firstName("Ava")
                .lastName("Patel")
                .email("ava@worksy.com")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 3, 1))
                .department(engineering)
                .role(developerRole)
                .build();
        existing.setId(5L);

        when(employeeRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(employeeRepository.save(existing)).thenReturn(existing);

        EmployeeResponse response = employeeService.deactivateEmployee(5L);

        assertThat(response.status()).isEqualTo(EmployeeStatus.INACTIVE);
        verify(employeeRepository).save(existing);
    }
}
