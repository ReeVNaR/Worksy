package com.worksy.modules.ticketing;

import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.organization.repository.RoleRepository;
import com.worksy.modules.ticketing.event.TicketAssignedEvent;
import com.worksy.modules.ticketing.event.TicketResolvedEvent;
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
class TicketingIntegrationTest {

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

    private Department itDept;
    private Employee reporter;
    private Employee unrelatedEmployee;
    private Employee supportAgent;
    private Employee admin;

    private String reporterToken;
    private String unrelatedToken;
    private String agentToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        itDept = departmentRepository.save(Department.builder()
                .name("IT Helpdesk Test")
                .code("IT_TKT")
                .build());

        Role empRole = roleRepository.save(Role.builder().name("EMPLOYEE").build());
        Role agentRole = roleRepository.save(Role.builder().name("SUPPORT_AGENT").build());
        Role adminRole = roleRepository.save(Role.builder().name("ADMIN").build());

        reporter = saveEmployee("TK-001", "Riya", "Sen", "riya.tkt@worksy.test", empRole);
        unrelatedEmployee = saveEmployee("TK-002", "Karan", "Gill", "karan.tkt@worksy.test", empRole);
        supportAgent = saveEmployee("TK-003", "Dev", "Nair", "dev.tkt@worksy.test", agentRole);
        admin = saveEmployee("TK-004", "Meera", "Iyer", "meera.tkt@worksy.test", adminRole);

        reporterToken = login("riya.tkt@worksy.test");
        unrelatedToken = login("karan.tkt@worksy.test");
        agentToken = login("dev.tkt@worksy.test");
        adminToken = login("meera.tkt@worksy.test");
    }

    @Test
    void fullTicketingWorkflowVisibilityTriageAssignmentCommentsAndResolution() throws Exception {
        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"No auth\",\"description\":\"Should fail\",\"category\":\"ACCESS\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult createResult = mockMvc.perform(post("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Cannot access staging VPN",
                                  "description": "MFA prompt loops after password entry.",
                                  "category": "ACCESS",
                                  "priority": "MEDIUM",
                                  "departmentId": %d
                                }
                                """.formatted(itDept.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.data.reporter.id").value(reporter.getId()))
                .andReturn();

        long ticketId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Unrelated employee cannot view ticket, view comments, comment, or access triage queue
        mockMvc.perform(get("/api/v1/tickets/{id}", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + unrelatedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Snooping\",\"internalNote\":false}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/tickets/{id}/assign", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + supportAgent.getId() + "}"))
                .andExpect(status().isForbidden());

        // Support agent filters unassigned OPEN queue, assigns, and updates priority
        mockMvc.perform(get("/api/v1/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .param("status", "OPEN")
                        .param("unassignedOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(ticketId));

        mockMvc.perform(patch("/api/v1/tickets/{id}/assign", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + supportAgent.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignee.id").value(supportAgent.getId()));

        assertThat(applicationEvents.stream(TicketAssignedEvent.class).count()).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/tickets/{id}/priority", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priority\":\"URGENT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.priority").value("URGENT"));

        // Invalid transition OPEN -> CLOSED is rejected with 400
        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isBadRequest());

        // Move OPEN -> IN_PROGRESS
        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        // Internal note hidden from reporter; public comment visible to both
        mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Checking Okta token logs\",\"internalNote\":true}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Please retry login now.\",\"internalNote\":false}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].content").value("Please retry login now."));

        mockMvc.perform(get("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)));

        // Resolve -> emits TicketResolvedEvent, then Close
        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolvedAt").isNotEmpty());

        assertThat(applicationEvents.stream(TicketResolvedEvent.class).count()).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + reporterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Still open?\",\"internalNote\":false}"))
                .andExpect(status().isConflict());
    }

    private Employee saveEmployee(String code, String first, String last, String email, Role role) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode("TicketPass123!"))
                .jobTitle("Staff")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(itDept)
                .role(role)
                .build());
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"TicketPass123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }
}
