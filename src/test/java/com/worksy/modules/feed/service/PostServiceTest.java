package com.worksy.modules.feed.service;

import com.worksy.modules.feed.dto.CreatePostRequest;
import com.worksy.modules.feed.dto.PostResponse;
import com.worksy.modules.feed.dto.UpdatePostRequest;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.PostType;
import com.worksy.modules.feed.mapper.FeedMapper;
import com.worksy.modules.feed.repository.CommentRepository;
import com.worksy.modules.feed.repository.LikeRepository;
import com.worksy.modules.feed.repository.PostRepository;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private PostRepository postRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private LikeRepository likeRepository;
    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private EmployeeRepository employeeRepository;

    private PostService postService;

    private Employee regularEmployee;
    private Employee otherEmployee;
    private Employee hrManager;
    private Employee admin;

    @BeforeEach
    void setUp() {
        FeedAccessSupport accessSupport = new FeedAccessSupport(employeeRepository);
        postService = new PostService(
                postRepository,
                commentRepository,
                likeRepository,
                departmentRepository,
                employeeRepository,
                accessSupport,
                new FeedMapper()
        );

        Department eng = Department.builder().name("Engineering").code("ENG").build();
        eng.setId(1L);

        regularEmployee = buildEmployee(10L, "ava@worksy.com", "EMPLOYEE", eng);
        otherEmployee = buildEmployee(11L, "liam@worksy.com", "EMPLOYEE", eng);
        hrManager = buildEmployee(12L, "hr@worksy.com", "HR_MANAGER", eng);
        admin = buildEmployee(13L, "admin@worksy.com", "ADMIN", eng);
    }

    @Test
    void createPost_derivesAuthorAndDefaultsToUpdate() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com"))
                .thenReturn(Optional.of(regularEmployee));
        when(postRepository.save(any(Post.class))).thenAnswer(inv -> {
            Post saved = inv.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        when(commentRepository.countByPostId(100L)).thenReturn(0L);
        when(likeRepository.findAllByPostId(100L)).thenReturn(List.of());

        PostResponse response = postService.createPost(
                new CreatePostRequest("Hello team", "First day update!", null, null, null),
                "ava@worksy.com"
        );

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.postType()).isEqualTo(PostType.UPDATE);
        assertThat(response.pinned()).isFalse();
        assertThat(response.author().id()).isEqualTo(10L);
    }

    @Test
    void createPost_forbidsRegularEmployeeFromPublishingAnnouncementOrPinning() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com"))
                .thenReturn(Optional.of(regularEmployee));

        assertThatThrownBy(() -> postService.createPost(
                new CreatePostRequest("Policy", "Official notice", PostType.ANNOUNCEMENT, null, false),
                "ava@worksy.com"
        )).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> postService.createPost(
                new CreatePostRequest("Pinned", "Pinned update", PostType.UPDATE, null, true),
                "ava@worksy.com"
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void createPost_allowsHrManagerToPublishPinnedAnnouncement() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("hr@worksy.com"))
                .thenReturn(Optional.of(hrManager));
        when(postRepository.save(any(Post.class))).thenAnswer(inv -> {
            Post saved = inv.getArgument(0);
            saved.setId(101L);
            return saved;
        });
        when(commentRepository.countByPostId(101L)).thenReturn(0L);
        when(likeRepository.findAllByPostId(101L)).thenReturn(List.of());

        PostResponse response = postService.createPost(
                new CreatePostRequest("Holiday Notice", "Office closed Friday", PostType.ANNOUNCEMENT, null, true),
                "hr@worksy.com"
        );

        assertThat(response.postType()).isEqualTo(PostType.ANNOUNCEMENT);
        assertThat(response.pinned()).isTrue();
    }

    @Test
    void updatePost_forbidsNonAuthorEmployee() {
        Post existing = Post.builder().author(regularEmployee).content("Original").postType(PostType.UPDATE).build();
        existing.setId(55L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("liam@worksy.com"))
                .thenReturn(Optional.of(otherEmployee));
        when(postRepository.findWithDetailsById(55L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> postService.updatePost(
                55L,
                new UpdatePostRequest("Hacked", "Changed", null, null, null),
                "liam@worksy.com"
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deletePost_allowsAdminToDeleteAnotherEmployeesPost() {
        Post existing = Post.builder().author(regularEmployee).content("Original").postType(PostType.UPDATE).build();
        existing.setId(55L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("admin@worksy.com"))
                .thenReturn(Optional.of(admin));
        when(postRepository.findWithDetailsById(55L)).thenReturn(Optional.of(existing));

        postService.deletePost(55L, "admin@worksy.com");

        verify(postRepository).delete(existing);
        verify(postRepository).flush();
    }

    private Employee buildEmployee(Long id, String email, String roleName, Department department) {
        Role role = Role.builder().name(roleName).build();
        role.setId(id);
        Employee employee = Employee.builder()
                .employeeCode("EMP-" + id)
                .firstName("User" + id)
                .lastName("Test")
                .email(email)
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(department)
                .role(role)
                .build();
        employee.setId(id);
        return employee;
    }
}
