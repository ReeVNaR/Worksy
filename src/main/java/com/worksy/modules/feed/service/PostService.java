package com.worksy.modules.feed.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.feed.dto.CreatePostRequest;
import com.worksy.modules.feed.dto.PostResponse;
import com.worksy.modules.feed.dto.UpdatePostRequest;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.PostType;
import com.worksy.modules.feed.mapper.FeedMapper;
import com.worksy.modules.feed.repository.CommentRepository;
import com.worksy.modules.feed.repository.LikeRepository;
import com.worksy.modules.feed.repository.PostRepository;
import com.worksy.modules.feed.repository.PostSpecifications;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Business service for social feed posts and official organization announcements.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository likeRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final FeedAccessSupport feedAccessSupport;
    private final FeedMapper feedMapper;

    @Transactional
    public PostResponse createPost(CreatePostRequest request, String currentEmail) {
        Employee author = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        PostType postType = request.postType() != null ? request.postType() : PostType.UPDATE;
        boolean pinned = Boolean.TRUE.equals(request.pinned());

        enforceAnnouncementAndPinPermission(postType, pinned, author);

        Post post = Post.builder()
                .author(author)
                .department(resolveDepartment(request.departmentId()))
                .title(trimToNull(request.title()))
                .content(request.content().trim())
                .postType(postType)
                .pinned(pinned)
                .build();

        Post saved = postRepository.save(post);
        return toPostResponse(saved, author.getId());
    }

    public PostResponse getPostById(Long postId, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = findPostOrThrow(postId);
        return toPostResponse(post, currentEmployee.getId());
    }

    public PagedResponse<PostResponse> getFeed(
            String search,
            PostType postType,
            Long departmentId,
            Long authorId,
            Boolean pinned,
            Pageable pageable,
            String currentEmail
    ) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Page<Post> page = postRepository.findAll(
                PostSpecifications.withFilters(search, postType, departmentId, authorId, pinned),
                pageable
        );
        return PagedResponse.from(page.map(post -> toPostResponse(post, currentEmployee.getId())));
    }

    public PagedResponse<PostResponse> getPostsByEmployee(Long employeeId, Pageable pageable, String currentEmail) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }
        return getFeed(null, null, null, employeeId, null, pageable, currentEmail);
    }

    @Transactional
    public PostResponse updatePost(Long postId, UpdatePostRequest request, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = findPostOrThrow(postId);
        feedAccessSupport.assertOwnerOrAdmin(post.getAuthor().getId(), currentEmployee, "post");

        PostType targetType = request.postType() != null ? request.postType() : post.getPostType();
        boolean targetPinned = request.pinned() != null ? request.pinned() : post.isPinned();
        enforceAnnouncementAndPinPermission(targetType, targetPinned, currentEmployee);

        post.setTitle(trimToNull(request.title()));
        post.setContent(request.content().trim());
        post.setPostType(targetType);
        post.setPinned(targetPinned);
        post.setDepartment(resolveDepartment(request.departmentId()));

        Post saved = postRepository.save(post);
        return toPostResponse(saved, currentEmployee.getId());
    }

    @Transactional
    public void deletePost(Long postId, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = findPostOrThrow(postId);
        feedAccessSupport.assertOwnerOrAdmin(post.getAuthor().getId(), currentEmployee, "post");
        postRepository.delete(post);
        postRepository.flush();
    }

    private void enforceAnnouncementAndPinPermission(PostType postType, boolean pinned, Employee actor) {
        if ((postType == PostType.ANNOUNCEMENT || pinned) && !feedAccessSupport.canPublishAnnouncements(actor)) {
            throw new AccessDeniedException("Only ADMIN or HR_MANAGER can publish announcements or pin posts");
        }
    }

    private Post findPostOrThrow(Long postId) {
        return postRepository.findWithDetailsById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }

    private Department resolveDepartment(Long departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
    }

    private PostResponse toPostResponse(Post post, Long currentEmployeeId) {
        long commentCount = commentRepository.countByPostId(post.getId());
        return feedMapper.toPostResponse(
                post,
                commentCount,
                likeRepository.findAllByPostId(post.getId()),
                currentEmployeeId
        );
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
