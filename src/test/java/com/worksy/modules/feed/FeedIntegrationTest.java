package com.worksy.modules.feed;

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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource("classpath:test-security.properties")
class FeedIntegrationTest {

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
    private Employee alice;
    private Employee bob;
    private Employee hrManager;
    private Employee admin;

    private String aliceToken;
    private String bobToken;
    private String hrToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        engineering = departmentRepository.save(Department.builder()
                .name("Feed Test Engineering")
                .code("FEED_ENG")
                .build());

        Role empRole = roleRepository.save(Role.builder().name("EMPLOYEE").build());
        Role hrRole = roleRepository.save(Role.builder().name("HR_MANAGER").build());
        Role adminRole = roleRepository.save(Role.builder().name("ADMIN").build());

        alice = saveEmployee("FD-001", "Alice", "Roy", "alice.feed@worksy.test", empRole);
        bob = saveEmployee("FD-002", "Bob", "Sen", "bob.feed@worksy.test", empRole);
        hrManager = saveEmployee("FD-003", "Hannah", "Rao", "hr.feed@worksy.test", hrRole);
        admin = saveEmployee("FD-004", "Arjun", "Das", "admin.feed@worksy.test", adminRole);

        aliceToken = login("alice.feed@worksy.test");
        bobToken = login("bob.feed@worksy.test");
        hrToken = login("hr.feed@worksy.test");
        adminToken = login("admin.feed@worksy.test");
    }

    @Test
    void unauthenticatedAccessToFeedIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/posts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createRetrieveUpdateAndDeletePostWithOwnershipAndAdminOverride() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/v1/posts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Sprint Demo",
                                  "content": "Demo starts at 4 PM today.",
                                  "postType": "UPDATE",
                                  "departmentId": %d
                                }
                                """.formatted(engineering.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.author.id").value(alice.getId()))
                .andExpect(jsonPath("$.data.department.code").value("FEED_ENG"))
                .andExpect(jsonPath("$.data.postType").value("UPDATE"))
                .andReturn();

        long postId = extractId(createResult);

        mockMvc.perform(get("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Sprint Demo"));

        mockMvc.perform(get("/api/v1/posts/employee/{employeeId}", alice.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        mockMvc.perform(put("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Tampered\",\"content\":\"Should fail\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Sprint Demo Updated",
                                  "content": "Demo moved to 4:30 PM.",
                                  "departmentId": %d
                                }
                                """.formatted(engineering.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Sprint Demo Updated"));

        mockMvc.perform(delete("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/posts/{id}", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void reactionsEnforceUniquenessAndReturnCountsAndUserState() throws Exception {
        long postId = createPost(aliceToken, "Coffee Meetup", "Joining at 3 PM?", "UPDATE", false);

        mockMvc.perform(post("/api/v1/posts/{postId}/reactions", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"CELEBRATE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.countsByType.CELEBRATE").value(1))
                .andExpect(jsonPath("$.data.reactedByCurrentEmployee").value(true))
                .andExpect(jsonPath("$.data.currentEmployeeReaction").value("CELEBRATE"));

        mockMvc.perform(post("/api/v1/posts/{postId}/reactions", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LIKE\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/posts/{postId}/reactions", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LOVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.countsByType.LOVE").value(1))
                .andExpect(jsonPath("$.data.currentEmployeeReaction").value("LOVE"));

        mockMvc.perform(get("/api/v1/posts/{postId}/reactions", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.reactedByCurrentEmployee").value(false));

        mockMvc.perform(delete("/api/v1/posts/{postId}/reactions", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.reactedByCurrentEmployee").value(false));
    }

    @Test
    void commentsAndThreadedRepliesSupportCrudAndCascadeCleanup() throws Exception {
        long postId = createPost(aliceToken, "Architecture Notes", "Thoughts on caching?", "UPDATE", false);
        long otherPostId = createPost(aliceToken, "Other Post", "Another thread", "UPDATE", false);

        MvcResult parentResult = mockMvc.perform(post("/api/v1/posts/{postId}/comments", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Looks great!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.author.id").value(bob.getId()))
                .andReturn();
        long parentId = extractId(parentResult);

        mockMvc.perform(post("/api/v1/posts/{postId}/comments", otherPostId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Wrong post\",\"parentCommentId\":" + parentId + "}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/posts/{postId}/comments", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Thanks Bob!\",\"parentCommentId\":" + parentId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.parentCommentId").value(parentId));

        mockMvc.perform(get("/api/v1/posts/{postId}/comments", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .param("topLevelOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].replyCount").value(1));

        mockMvc.perform(put("/api/v1/posts/{postId}/comments/{commentId}", postId, parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Unauthorized edit\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/posts/{postId}/comments/{commentId}", postId, parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Looks great and clean!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Looks great and clean!"));

        mockMvc.perform(delete("/api/v1/posts/{postId}/comments/{commentId}", postId, parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/posts/{postId}/comments", postId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void announcementsRequireHrOrAdminAndAppearPinnedFirstInFeed() throws Exception {
        mockMvc.perform(post("/api/v1/posts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Fake\",\"content\":\"Not allowed\",\"postType\":\"ANNOUNCEMENT\"}"))
                .andExpect(status().isForbidden());

        createPost(aliceToken, "Regular Update", "Normal feed post", "UPDATE", false);
        createPost(hrToken, "Annual Townhall", "All hands on Friday", "ANNOUNCEMENT", true);

        mockMvc.perform(get("/api/v1/posts/announcements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title").value("Annual Townhall"))
                .andExpect(jsonPath("$.data.content[0].author.id").value(hrManager.getId()));

        mockMvc.perform(get("/api/v1/posts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].pinned").value(true))
                .andExpect(jsonPath("$.data.content[0].postType").value("ANNOUNCEMENT"));

        mockMvc.perform(post("/api/v1/posts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.content").exists());
    }

    private Employee saveEmployee(String code, String first, String last, String email, Role role) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode("FeedPass123!"))
                .jobTitle("Engineer")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(engineering)
                .role(role)
                .build());
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"FeedPass123!\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asString();
    }

    private long createPost(String token, String title, String content, String postType, boolean pinned)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/posts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "content": "%s",
                                  "postType": "%s",
                                  "pinned": %s
                                }
                                """.formatted(title, content, postType, pinned)))
                .andExpect(status().isCreated())
                .andReturn();
        return extractId(result);
    }

    private long extractId(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("id").asLong();
    }
}
