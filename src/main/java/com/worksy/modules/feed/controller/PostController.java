package com.worksy.modules.feed.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.common.api.PagedResponse;
import com.worksy.modules.feed.dto.CreatePostRequest;
import com.worksy.modules.feed.dto.PostResponse;
import com.worksy.modules.feed.dto.UpdatePostRequest;
import com.worksy.modules.feed.entity.PostType;
import com.worksy.modules.feed.service.FeedAccessSupport;
import com.worksy.modules.feed.service.PostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for social feed posts and official organization announcements.
 */
@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;
    private final FeedAccessSupport feedAccessSupport;

    @PostMapping
    public ResponseEntity<ApiResponse<PostResponse>> createPost(
            @Valid @RequestBody CreatePostRequest request,
            Authentication authentication
    ) {
        PostResponse created = postService.createPost(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Post created successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> getFeed(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PostType postType,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long authorId,
            @RequestParam(required = false) Boolean pinned,
            @PageableDefault(size = 20, sort = {"pinned", "createdAt"}, direction = Sort.Direction.DESC)
            Pageable pageable,
            Authentication authentication
    ) {
        PagedResponse<PostResponse> feed = postService.getFeed(
                search, postType, departmentId, authorId, pinned, pageable, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(feed));
    }

    @GetMapping("/announcements")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> getAnnouncements(
            @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 20, sort = {"pinned", "createdAt"}, direction = Sort.Direction.DESC)
            Pageable pageable,
            Authentication authentication
    ) {
        PagedResponse<PostResponse> announcements = postService.getFeed(
                null, PostType.ANNOUNCEMENT, departmentId, null, null, pageable, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(announcements));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> getMyPosts(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            Authentication authentication
    ) {
        Long myId = feedAccessSupport.resolveCurrentEmployee(authentication.getName()).getId();
        return ResponseEntity.ok(ApiResponse.ok(postService.getPostsByEmployee(myId, pageable, authentication.getName())));
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<ApiResponse<PagedResponse<PostResponse>>> getPostsByEmployee(
            @PathVariable Long employeeId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                postService.getPostsByEmployee(employeeId, pageable, authentication.getName())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PostResponse>> getPostById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(postService.getPostById(id, authentication.getName())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PostResponse>> updatePost(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePostRequest request,
            Authentication authentication
    ) {
        PostResponse updated = postService.updatePost(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Post updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePost(
            @PathVariable Long id,
            Authentication authentication
    ) {
        postService.deletePost(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Post deleted successfully", null));
    }
}
