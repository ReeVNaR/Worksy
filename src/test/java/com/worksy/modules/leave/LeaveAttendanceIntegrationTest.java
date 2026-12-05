package com.worksy.modules.leave;

import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveType;
import com.worksy.modules.leave.event.LeaveAppliedEvent;
import com.worksy.modules.leave.event.LeaveReviewedEvent;
import com.worksy.modules.leave.repository.LeaveBalanceRepository;
import com.worksy.modules.notifications.entity.Notification;
import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.repository.NotificationRepository;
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
class LeaveAttendanceIntegrationTest {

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
    private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Employee manager;
    private Employee employee;
    private Employee hrManager;
    private LeaveBalance annualBalance;

    private String managerToken;
    private String employeeToken;
    private String hrToken;

    @BeforeEach
    void setUp() throws Exception {
        Department engineering = departmentRepository.save(Department.builder()
                .name("Leave Attendance Test Eng")
                .code("LA_ENG")
                .build());

        Role mgrRole = roleRepository.save(Role.builder().name("DEPT_MANAGER").build());
        Role empRole = roleRepository.save(Role.builder().name("EMPLOYEE").build());
        Role hrRole = roleRepository.save(Role.builder().name("HR_MANAGER").build());

        manager = saveEmployee("LA-001", "Vikram", "Joshi", "vikram.la@worksy.test", engineering, mgrRole, null);
        employee = saveEmployee("LA-002", "Neha", "Kulkarni", "neha.la@worksy.test", engineering, empRole, manager);
        hrManager = saveEmployee("LA-003", "Sonia", "Kapoor", "sonia.la@worksy.test", engineering, hrRole, null);

        annualBalance = leaveBalanceRepository.save(LeaveBalance.builder()
                .employee(employee)
                .leaveType(LeaveType.ANNUAL)
                .year(2026)
                .allocatedDays(12)
                .usedDays(0)
                .pendingDays(0)
                .build());

        managerToken = login("vikram.la@worksy.test");
        employeeToken = login("neha.la@worksy.test");
        hrToken = login("sonia.la@worksy.test");
    }

    @Test
    void attendanceClockInClockOutAndTeamAccessRules() throws Exception {
        LocalDate workDate = LocalDate.now();

        mockMvc.perform(post("/api/v1/attendance/clock-out")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workDate\":\"" + workDate + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/attendance/clock-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workMode\":\"HYBRID\",\"workDate\":\"" + workDate + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.workMode").value("HYBRID"))
                .andExpect(jsonPath("$.data.employeeCode").value("LA-002"));

        mockMvc.perform(post("/api/v1/attendance/clock-in")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workMode\":\"OFFICE\",\"workDate\":\"" + workDate + "\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/attendance/clock-out")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"workDate\":\"" + workDate + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.clockOutAt").isNotEmpty())
                .andExpect(jsonPath("$.data.totalMinutes").isNumber());

        mockMvc.perform(get("/api/v1/attendance/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .param("from", workDate.withDayOfMonth(1).toString())
                        .param("to", workDate.withDayOfMonth(workDate.lengthOfMonth()).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalDays").value(1))
                .andExpect(jsonPath("$.data.logs", hasSize(1)));

        mockMvc.perform(get("/api/v1/attendance/team")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .param("date", workDate.toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/attendance/team")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                        .param("date", workDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].employeeCode").value("LA-002"));
    }

    @Test
    void leaveOverlapInsufficientBalanceSelfApprovalAndApproveFlow() throws Exception {
        mockMvc.perform(get("/api/v1/leaves/balances/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .param("year", "2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].allocatedDays").value(12))
                .andExpect(jsonPath("$.data[0].remainingDays").value(12));

        MvcResult applyResult = mockMvc.perform(post("/api/v1/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType": "ANNUAL",
                                  "startDate": "2026-06-10",
                                  "endDate": "2026-06-12",
                                  "reason": "Annual vacation"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalDays").value(3))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.approverId").value(manager.getId()))
                .andReturn();

        long leaveId = objectMapper.readTree(applyResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        assertThat(applicationEvents.stream(LeaveAppliedEvent.class).count()).isEqualTo(1);

        // Overlapping request returns 409 and does not alter pendingDays
        mockMvc.perform(post("/api/v1/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType": "ANNUAL",
                                  "startDate": "2026-06-11",
                                  "endDate": "2026-06-13",
                                  "reason": "Overlap"
                                }
                                """))
                .andExpect(status().isConflict());

        // Insufficient balance returns 400
        mockMvc.perform(post("/api/v1/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType": "ANNUAL",
                                  "startDate": "2026-07-01",
                                  "endDate": "2026-07-15",
                                  "reason": "Exceeds balance"
                                }
                                """))
                .andExpect(status().isBadRequest());

        LeaveBalance afterChecks = leaveBalanceRepository.findById(annualBalance.getId()).orElseThrow();
        assertThat(afterChecks.getPendingDays()).isEqualTo(3);

        // Self-approval is blocked with 403 Forbidden
        mockMvc.perform(patch("/api/v1/leaves/{id}/review", leaveId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        // Manager views pending queue and approves
        mockMvc.perform(get("/api/v1/leaves/pending-approvals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].id").value(leaveId));

        mockMvc.perform(patch("/api/v1/leaves/{id}/review", leaveId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"reviewerComment\":\"Approved!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        assertThat(applicationEvents.stream(LeaveReviewedEvent.class).count()).isEqualTo(1);

        LeaveBalance afterApproval = leaveBalanceRepository.findById(annualBalance.getId()).orElseThrow();
        assertThat(afterApproval.getPendingDays()).isZero();
        assertThat(afterApproval.getUsedDays()).isEqualTo(3);
        assertThat(afterApproval.getRemainingDays()).isEqualTo(9);
    }

    @Test
    void rejectAndCancelRestoreAvailableBalanceAndNotificationsWork() throws Exception {
        MvcResult firstApply = mockMvc.perform(post("/api/v1/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType": "ANNUAL",
                                  "startDate": "2026-08-01",
                                  "endDate": "2026-08-02",
                                  "reason": "Personal"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long firstId = objectMapper.readTree(firstApply.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/leaves/{id}/review", firstId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"reviewerComment\":\"Busy week\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        LeaveBalance afterReject = leaveBalanceRepository.findById(annualBalance.getId()).orElseThrow();
        assertThat(afterReject.getPendingDays()).isZero();
        assertThat(afterReject.getRemainingDays()).isEqualTo(12);

        MvcResult secondApply = mockMvc.perform(post("/api/v1/leaves")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType": "ANNUAL",
                                  "startDate": "2026-09-01",
                                  "endDate": "2026-09-02",
                                  "reason": "Changed plans"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = objectMapper.readTree(secondApply.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/leaves/{id}/cancel", secondId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        LeaveBalance afterCancel = leaveBalanceRepository.findById(annualBalance.getId()).orElseThrow();
        assertThat(afterCancel.getPendingDays()).isZero();
        assertThat(afterCancel.getRemainingDays()).isEqualTo(12);

        // Verify notification API read & mark-read flow
        Notification notif = notificationRepository.save(Notification.builder()
                .recipient(employee)
                .actor(manager)
                .type(NotificationType.LEAVE_REVIEWED)
                .title("Leave Request APPROVED")
                .message("Approved")
                .referenceType("LEAVE_REQUEST")
                .referenceId(firstId)
                .build());

        mockMvc.perform(get("/api/v1/notifications/me/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", notif.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));
    }

    private Employee saveEmployee(
            String code, String first, String last, String email,
            Department dept, Role role, Employee mgr
    ) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode("LeavePass123!"))
                .jobTitle("Staff")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(dept)
                .role(role)
                .manager(mgr)
                .build());
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"LeavePass123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }
}
