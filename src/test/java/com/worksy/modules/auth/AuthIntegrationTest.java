package com.worksy.modules.auth;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource("classpath:test-security.properties")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Department engineering;
    private Role adminRole;
    private Role employeeRole;
    private Employee admin;
    private Employee regularEmployee;

    @BeforeEach
    void setUp() {
        engineering = departmentRepository.save(Department.builder()
                .name("Auth Test Engineering")
                .code("AUTH_ENG")
                .build());

        adminRole = roleRepository.save(Role.builder()
                .name("ADMIN")
                .description("Administrator")
                .build());

        employeeRole = roleRepository.save(Role.builder()
                .name("EMPLOYEE")
                .description("Standard employee")
                .build());

        admin = employeeRepository.save(Employee.builder()
                .employeeCode("AUTH-ADM-01")
                .firstName("Admin")
                .lastName("User")
                .email("admin.auth@worksy.test")
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2024, 1, 10))
                .department(engineering)
                .role(adminRole)
                .build());

        regularEmployee = employeeRepository.save(Employee.builder()
                .employeeCode("AUTH-EMP-01")
                .firstName("Priya")
                .lastName("Nair")
                .email("priya.nair@worksy.test")
                .passwordHash(passwordEncoder.encode("EmpPass123!"))
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2024, 6, 1))
                .department(engineering)
                .role(employeeRole)
                .build());
    }

    @Test
    void healthIsPublicWhileProtectedEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));

        mockMvc.perform(get("/api/v1/employees"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginMeAndLogoutFlowEnforcesJwtAndRevocation() throws Exception {
        String token = loginAndExtractToken("priya.nair@worksy.test", "EmpPass123!");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("priya.nair@worksy.test"))
                .andExpect(jsonPath("$.data.role.name").value("EMPLOYEE"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("passwordHash"))));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token has been revoked"));
    }

    @Test
    void invalidCredentialsAndMissingPasswordAreRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"priya.nair@worksy.test\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized());

        employeeRepository.save(Employee.builder()
                .employeeCode("AUTH-NOPW-01")
                .firstName("No")
                .lastName("Password")
                .email("nopw@worksy.test")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(engineering)
                .role(employeeRole)
                .build());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nopw@worksy.test\",\"password\":\"Anything123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacRestrictsWriteEndpointsToAdminAndHrManager() throws Exception {
        String employeeToken = loginAndExtractToken("priya.nair@worksy.test", "EmpPass123!");
        String adminToken = loginAndExtractToken("admin.auth@worksy.test", "AdminPass123!");

        mockMvc.perform(get("/api/v1/departments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "AUTH-EMP-99",
                                  "firstName": "Blocked",
                                  "lastName": "Create",
                                  "email": "blocked@worksy.test",
                                  "hireDate": "2025-02-01",
                                  "departmentId": %d,
                                  "roleId": %d
                                }
                                """.formatted(engineering.getId(), employeeRole.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "AUTH-EMP-99",
                                  "firstName": "Onboarded",
                                  "lastName": "User",
                                  "email": "onboarded@worksy.test",
                                  "hireDate": "2025-02-01",
                                  "departmentId": %d,
                                  "roleId": %d,
                                  "initialPassword": "InitialPass123!"
                                }
                                """.formatted(engineering.getId(), employeeRole.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.employeeCode").value("AUTH-EMP-99"));

        String onboardedToken = loginAndExtractToken("onboarded@worksy.test", "InitialPass123!");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + onboardedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("onboarded@worksy.test"));
    }

    @Test
    void inactiveAndTerminatedEmployeesCannotLoginOrUseExistingTokens() throws Exception {
        String employeeToken = loginAndExtractToken("priya.nair@worksy.test", "EmpPass123!");
        String adminToken = loginAndExtractToken("admin.auth@worksy.test", "AdminPass123!");

        mockMvc.perform(patch("/api/v1/employees/{id}/status", regularEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Employee account is inactive or terminated"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"priya.nair@worksy.test\",\"password\":\"EmpPass123!\"}"))
                .andExpect(status().isUnauthorized());

        regularEmployee.setStatus(EmployeeStatus.TERMINATED);
        employeeRepository.save(regularEmployee);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"priya.nair@worksy.test\",\"password\":\"EmpPass123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordAndAdminSetPasswordWorkWithBcrypt() throws Exception {
        String employeeToken = loginAndExtractToken("priya.nair@worksy.test", "EmpPass123!");
        String adminToken = loginAndExtractToken("admin.auth@worksy.test", "AdminPass123!");

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"WrongOld!\",\"newPassword\":\"NewEmpPass123!\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"EmpPass123!\",\"newPassword\":\"NewEmpPass123!\"}"))
                .andExpect(status().isOk());

        loginAndExtractToken("priya.nair@worksy.test", "NewEmpPass123!");

        mockMvc.perform(put("/api/v1/auth/employees/{id}/password", regularEmployee.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"ResetByAdmin123!\"}"))
                .andExpect(status().isOk());

        loginAndExtractToken("priya.nair@worksy.test", "ResetByAdmin123!");
    }

    private String loginAndExtractToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }
}
