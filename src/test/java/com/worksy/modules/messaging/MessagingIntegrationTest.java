package com.worksy.modules.messaging;

import com.worksy.modules.messaging.event.DirectMessageSentEvent;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
@TestPropertySource("classpath:test-security.properties")
class MessagingIntegrationTest {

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

    private Department engDept;
    private Department salesDept;
    private Employee engAlice;
    private Employee salesBob;

    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void setUp() throws Exception {
        engDept = departmentRepository.save(Department.builder().name("Msg Eng").code("MSG_ENG").build());
        salesDept = departmentRepository.save(Department.builder().name("Msg Sales").code("MSG_SLS").build());
        Role empRole = roleRepository.save(Role.builder().name("EMPLOYEE").build());

        engAlice = saveEmployee("MSG-001", "Alice", "Kim", "alice.msg@worksy.test", engDept, empRole);
        salesBob = saveEmployee("MSG-002", "Bob", "Lee", "bob.msg@worksy.test", salesDept, empRole);

        aliceToken = login("alice.msg@worksy.test");
        bobToken = login("bob.msg@worksy.test");
    }

    @Test
    void channelsEnforceSlugUniquenessVisibilityAndArchiveRules() throws Exception {
        MvcResult publicChannel = mockMvc.perform(post("/api/v1/channels")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Company Watercooler",
                                  "description": "Casual chat",
                                  "channelType": "PUBLIC"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("company-watercooler"))
                .andReturn();
        long publicId = extractId(publicChannel);

        // Duplicate slug rejected with 409
        mockMvc.perform(post("/api/v1/channels")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Duplicate\",\"slug\":\"company-watercooler\",\"channelType\":\"PUBLIC\"}"))
                .andExpect(status().isConflict());

        // Department channel scoped to engDept
        MvcResult deptChannel = mockMvc.perform(post("/api/v1/channels")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Engineering Standup",
                                  "channelType": "DEPARTMENT",
                                  "departmentId": %d
                                }
                                """.formatted(engDept.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long deptChannelId = extractId(deptChannel);

        // Sales Bob cannot view or post in Engineering department channel
        mockMvc.perform(get("/api/v1/channels/{id}", deptChannelId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/channels/{id}/messages", deptChannelId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Not in eng\"}"))
                .andExpect(status().isForbidden());

        // Both can post & read in PUBLIC channel
        mockMvc.perform(post("/api/v1/channels/{id}/messages", publicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Good morning everyone!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messageType").value("CHANNEL"))
                .andExpect(jsonPath("$.data.channelId").value(publicId));

        mockMvc.perform(get("/api/v1/channels/{id}/messages", publicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        // Creator archives channel; further posting returns 409
        mockMvc.perform(patch("/api/v1/channels/{id}/archive", publicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));

        mockMvc.perform(post("/api/v1/channels/{id}/messages", publicId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"After archive\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void directMessagesSupportSendReadEditDeleteAndNotifications() throws Exception {
        mockMvc.perform(post("/api/v1/messages/direct")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientId\":" + engAlice.getId() + ",\"content\":\"Self DM\"}"))
                .andExpect(status().isBadRequest());

        MvcResult dmResult = mockMvc.perform(post("/api/v1/messages/direct")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientId": %d,
                                  "content": "Hey Bob, can we sync on Q4 targets?"
                                }
                                """.formatted(salesBob.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.messageType").value("DIRECT"))
                .andExpect(jsonPath("$.data.recipient.id").value(salesBob.getId()))
                .andReturn();
        long msgId = extractId(dmResult);

        assertThat(applicationEvents.stream(DirectMessageSentEvent.class).count()).isEqualTo(1);

        mockMvc.perform(get("/api/v1/messages/direct/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        // Sender cannot mark recipient's DM as read
        mockMvc.perform(patch("/api/v1/messages/{id}/read", msgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/messages/{id}/read", msgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/messages/direct/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        // Edit & delete restricted to sender
        mockMvc.perform(put("/api/v1/messages/{id}", msgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Not sender\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/messages/{id}", msgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hey Bob, can we sync at 3 PM?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edited").value(true));

        mockMvc.perform(get("/api/v1/messages/direct/{employeeId}", engAlice.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].content").value("Hey Bob, can we sync at 3 PM?"));

        mockMvc.perform(delete("/api/v1/messages/{id}", msgId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk());
    }

    private Employee saveEmployee(
            String code, String first, String last, String email, Department dept, Role role
    ) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode("MsgPass123!"))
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
                        .content("{\"email\":\"%s\",\"password\":\"MsgPass123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }

    private long extractId(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("id").asLong();
    }
}
