package com.worksy.modules.organization;

import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.organization.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource("classpath:test-security.properties")
@WithMockUser(username = "admin@worksy.test", roles = "ADMIN")
class OrganizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    private Department engineering;
    private Department peopleOps;
    private Role employeeRole;
    private Employee manager;

    @BeforeEach
    void setUp() {
        engineering = departmentRepository.save(Department.builder()
                .name("IT Engineering Test")
                .code("ENG_TEST")
                .description("Software engineering")
                .build());

        peopleOps = departmentRepository.save(Department.builder()
                .name("People Operations Test")
                .code("HR_TEST")
                .description("Human resources")
                .build());

        employeeRole = roleRepository.save(Role.builder()
                .name("ROLE_TEST_EMP")
                .description("Standard employee")
                .build());

        manager = employeeRepository.save(Employee.builder()
                .employeeCode("IT-MGR-01")
                .firstName("Rohan")
                .lastName("Mehta")
                .email("rohan.mehta@worksy.test")
                .jobTitle("Engineering Manager")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2023, 1, 15))
                .department(engineering)
                .role(employeeRole)
                .build());
    }

    @Test
    void createAndRetrieveEmployeeSuccessfully() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "IT-EMP-100",
                                  "firstName": "Ananya",
                                  "lastName": "Sharma",
                                  "email": "Ananya.Sharma@Worksy.Test",
                                  "jobTitle": "Software Engineer",
                                  "phone": "+91-9876543210",
                                  "hireDate": "2025-02-01",
                                  "departmentId": %d,
                                  "roleId": %d,
                                  "managerId": %d
                                }
                                """.formatted(engineering.getId(), employeeRole.getId(), manager.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.employeeCode").value("IT-EMP-100"))
                .andExpect(jsonPath("$.data.email").value("ananya.sharma@worksy.test"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.department.code").value("ENG_TEST"))
                .andExpect(jsonPath("$.data.role.name").value("ROLE_TEST_EMP"))
                .andExpect(jsonPath("$.data.manager.employeeCode").value("IT-MGR-01"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedAt").isNotEmpty());

        Employee created = employeeRepository.findByEmployeeCodeIgnoreCase("IT-EMP-100").orElseThrow();

        mockMvc.perform(get("/api/v1/employees/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("ananya.sharma@worksy.test"));
    }

    @Test
    void duplicateEmailAndEmployeeCodeAreRejectedWithConflict() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "IT-NEW-01",
                                  "firstName": "Duplicate",
                                  "lastName": "Email",
                                  "email": "ROHAN.MEHTA@WORKSY.TEST",
                                  "hireDate": "2025-02-01",
                                  "departmentId": %d,
                                  "roleId": %d
                                }
                                """.formatted(engineering.getId(), employeeRole.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already exists: rohan.mehta@worksy.test"));

        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "it-mgr-01",
                                  "firstName": "Duplicate",
                                  "lastName": "Code",
                                  "email": "unique.person@worksy.test",
                                  "hireDate": "2025-02-01",
                                  "departmentId": %d,
                                  "roleId": %d
                                }
                                """.formatted(engineering.getId(), employeeRole.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Employee code already exists: it-mgr-01"));
    }

    @Test
    void updateAndDeactivateEmployeeWorkflow() throws Exception {
        mockMvc.perform(put("/api/v1/employees/{id}", manager.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "IT-MGR-01",
                                  "firstName": "Rohan",
                                  "lastName": "Mehta",
                                  "email": "rohan.updated@worksy.test",
                                  "jobTitle": "Principal Engineer",
                                  "phone": "+91-9000000001",
                                  "status": "ON_LEAVE",
                                  "hireDate": "2023-01-15",
                                  "departmentId": %d,
                                  "roleId": %d
                                }
                                """.formatted(peopleOps.getId(), employeeRole.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("rohan.updated@worksy.test"))
                .andExpect(jsonPath("$.data.jobTitle").value("Principal Engineer"))
                .andExpect(jsonPath("$.data.status").value("ON_LEAVE"))
                .andExpect(jsonPath("$.data.department.code").value("HR_TEST"));

        mockMvc.perform(patch("/api/v1/employees/{id}/status", manager.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void searchFilterPaginationAndDepartmentsWorkAgainstMySql() throws Exception {
        employeeRepository.save(Employee.builder()
                .employeeCode("HR-EMP-02")
                .firstName("Kabir")
                .lastName("Verma")
                .email("kabir.verma@worksy.test")
                .jobTitle("HR Specialist")
                .status(EmployeeStatus.ON_LEAVE)
                .hireDate(LocalDate.of(2024, 5, 10))
                .department(peopleOps)
                .role(employeeRole)
                .build());

        employeeRepository.save(Employee.builder()
                .employeeCode("IT-EMP-03")
                .firstName("Mira")
                .lastName("Nair")
                .email("mira.nair@worksy.test")
                .jobTitle("Staff Engineer")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2024, 7, 1))
                .department(engineering)
                .role(employeeRole)
                .build());

        mockMvc.perform(get("/api/v1/employees")
                        .param("departmentId", engineering.getId().toString())
                        .param("status", "ACTIVE")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "firstName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].firstName").value("Mira"))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2));

        mockMvc.perform(get("/api/v1/employees")
                        .param("search", "kabir"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].employeeCode").value("HR-EMP-02"));

        mockMvc.perform(get("/api/v1/departments")
                        .param("search", "ENG_TEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].code").value("ENG_TEST"))
                .andExpect(jsonPath("$.data.content[0].employeeCount").value(2));

        mockMvc.perform(get("/api/v1/departments/{id}", peopleOps.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("HR_TEST"))
                .andExpect(jsonPath("$.data.employeeCount").value(1));

        mockMvc.perform(get("/api/v1/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.name=='ROLE_TEST_EMP')]").isNotEmpty());
    }

    @Test
    void returns404And400ForMissingAndInvalidRequests() throws Exception {
        mockMvc.perform(get("/api/v1/employees/999999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/departments/999999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.employeeCode").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }
}
