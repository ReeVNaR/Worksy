package com.worksy.modules.hr;

import com.worksy.modules.hr.event.HrRequestReviewedEvent;
import com.worksy.modules.hr.event.HrRequestSubmittedEvent;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
@TestPropertySource("classpath:test-security.properties")
class HrRequestIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ApplicationEvents applicationEvents;
    @Autowired
    private DepartmentRepository departmentRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Department dept;
    private Employee applicant;
    private Employee unrelated;
    private Employee hrManager;

    private String applicantToken;
    private String unrelatedToken;
    private String hrToken;

    @BeforeEach
    void setUp() throws Exception {
        dept = departmentRepository.save(Department.builder().name("HR Test Dept").code("HR_MOD").build());
        Role empRole = roleRepository.save(Role.builder().name("EMPLOYEE").build());
        Role hrRole = roleRepository.save(Role.builder().name("HR_MANAGER").build());

        applicant = saveEmployee("HR-001", "Asha", "Verma", "asha.hr@worksy.test", empRole);
        unrelated = saveEmployee("HR-002", "Nikhil", "Rao", "nikhil.hr@worksy.test", empRole);
        hrManager = saveEmployee("HR-003", "Kavya", "Menon", "kavya.hr@worksy.test", hrRole);

        applicantToken = login("asha.hr@worksy.test");
        unrelatedToken = login("nikhil.hr@worksy.test");
        hrToken = login("kavya.hr@worksy.test");
    }

    @Test
    void hrRequestSubmitQueueVisibilityReviewAndCancelFlow() throws Exception {
        MvcResult submitResult = mockMvc.perform(post("/api/v1/hr-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + applicantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestType": "DOCUMENT",
                                  "subject": "Salary certificate",
                                  "details": "Required for apartment rental application."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.employeeId").value(applicant.getId()))
                .andReturn();

        long requestId = objectMapper.readTree(submitResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        assertThat(applicationEvents.stream(HrRequestSubmittedEvent.class).count()).isEqualTo(1);

        // Unrelated employee denied queue & single-item view
        mockMvc.perform(get("/api/v1/hr-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/hr-requests/{id}", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken))
                .andExpect(status().isForbidden());

        // HR reviews IN_REVIEW -> APPROVED
        mockMvc.perform(get("/api/v1/hr-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hrToken)
                        .param("requestType", "DOCUMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        mockMvc.perform(patch("/api/v1/hr-requests/{id}/review", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"IN_REVIEW\",\"reviewerNotes\":\"Preparing letter\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_REVIEW"));

        mockMvc.perform(patch("/api/v1/hr-requests/{id}/review", requestId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"reviewerNotes\":\"Uploaded to portal\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.reviewedAt").isNotEmpty());

        assertThat(applicationEvents.stream(HrRequestReviewedEvent.class).count()).isEqualTo(1);

        // Second request cancelled by applicant
        MvcResult second = mockMvc.perform(post("/api/v1/hr-requests")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + applicantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requestType": "REMOTE_WORK",
                                  "subject": "Temporary WFH",
                                  "details": "Working from hometown for 3 days.",
                                  "startDate": "2026-10-01",
                                  "endDate": "2026-10-03"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = objectMapper.readTree(second.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/hr-requests/{id}/cancel", secondId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/hr-requests/{id}/cancel", secondId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + applicantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    private Employee saveEmployee(String code, String first, String last, String email, Role role) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode("HrPass123!"))
                .jobTitle("Staff")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(dept)
                .role(role)
                .build());
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"HrPass123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }
}
