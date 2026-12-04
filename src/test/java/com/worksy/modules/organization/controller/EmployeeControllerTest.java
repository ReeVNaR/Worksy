package com.worksy.modules.organization.controller;

import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.GlobalExceptionHandler;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.auth.config.SecurityConfig;
import com.worksy.modules.auth.security.JwtAuthenticationFilter;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = EmployeeController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {SecurityConfig.class, JwtAuthenticationFilter.class}
        )
)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class EmployeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeService employeeService;

    @Test
    void createEmployee_returns201Created() throws Exception {
        EmployeeResponse response = EmployeeResponse.builder()
                .id(1L)
                .employeeCode("EMP-101")
                .firstName("Ava")
                .lastName("Patel")
                .email("ava@worksy.com")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 3, 1))
                .department(EmployeeResponse.DepartmentSummary.builder().id(1L).name("Engineering").code("ENG").build())
                .role(EmployeeResponse.RoleSummary.builder().id(1L).name("EMPLOYEE").build())
                .build();

        when(employeeService.createEmployee(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "EMP-101",
                                  "firstName": "Ava",
                                  "lastName": "Patel",
                                  "email": "ava@worksy.com",
                                  "hireDate": "2025-03-01",
                                  "departmentId": 1,
                                  "roleId": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.employeeCode").value("EMP-101"));
    }

    @Test
    void createEmployee_returns400WithFieldErrorsWhenInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "",
                                  "firstName": "",
                                  "lastName": "Patel",
                                  "email": "not-an-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.employeeCode").value("Employee code is required"))
                .andExpect(jsonPath("$.fieldErrors.firstName").value("First name is required"))
                .andExpect(jsonPath("$.fieldErrors.email").value("Email must be a valid email address"))
                .andExpect(jsonPath("$.fieldErrors.hireDate").value("Hire date is required"))
                .andExpect(jsonPath("$.fieldErrors.departmentId").value("Department ID is required"))
                .andExpect(jsonPath("$.fieldErrors.roleId").value("Role ID is required"));
    }

    @Test
    void createEmployee_returns409WhenDuplicateEmail() throws Exception {
        when(employeeService.createEmployee(any()))
                .thenThrow(new ConflictException("Email already exists: ava@worksy.com"));

        mockMvc.perform(post("/api/v1/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeCode": "EMP-101",
                                  "firstName": "Ava",
                                  "lastName": "Patel",
                                  "email": "ava@worksy.com",
                                  "hireDate": "2025-03-01",
                                  "departmentId": 1,
                                  "roleId": 1
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Email already exists: ava@worksy.com"));
    }

    @Test
    void getEmployeeById_returns404WhenNotFound() throws Exception {
        when(employeeService.getEmployeeById(999L))
                .thenThrow(new ResourceNotFoundException("Employee not found with id: 999"));

        mockMvc.perform(get("/api/v1/employees/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Employee not found with id: 999"));
    }

    @Test
    void updateEmployeeStatus_returns400WhenStatusMissing() throws Exception {
        mockMvc.perform(patch("/api/v1/employees/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").value("Status is required"));
    }

    @Test
    void getEmployees_returns400WhenStatusFilterInvalid() throws Exception {
        mockMvc.perform(get("/api/v1/employees").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
