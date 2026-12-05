package com.worksy.modules.feed.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.feed.dto.CommentResponse;
import com.worksy.modules.feed.dto.CreateCommentRequest;
import com.worksy.modules.feed.dto.UpdateCommentRequest;
import com.worksy.modules.feed.entity.Comment;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.mapper.FeedMapper;
import com.worksy.modules.feed.repository.CommentRepository;
import com.worksy.modules.feed.repository.PostRepository;
import com.worksy.modules.organization.entity.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Business service for post comments and threaded replies.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final FeedAccessSupport feedAccessSupport;
    private final FeedMapper feedMapper;

    @Transactional
    public CommentResponse addComment(Long postId, CreateCommentRequest request, String currentEmail) {
        Employee author = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

        Comment parent = resolveParentComment(postId, request.parentCommentId());

        Comment comment = Comment.builder()
                .post(post)
                .author(author)
                .parentComment(parent)
                .content(request.content().trim())
                .build();

        Comment saved = commentRepository.save(comment);
        return feedMapper.toCommentResponse(saved, 0L);
    }

    public PagedResponse<CommentResponse> getCommentsForPost(
            Long postId,
            Long parentCommentId,
            boolean topLevelOnly,
            Pageable pageable
    ) {
        if (!postRepository.existsById(postId)) {
            throw new ResourceNotFoundException("Post not found with id: " + postId);
        }

        Page<Comment> page;
        if (parentCommentId != null) {
            if (commentRepository.findByIdAndPostId(parentCommentId, postId).isEmpty()) {
                throw new ResourceNotFoundException(
                        "Parent comment " + parentCommentId + " not found for post " + postId);
            }
            page = commentRepository.findByPostIdAndParentCommentId(postId, parentCommentId, pageable);
        } else if (topLevelOnly) {
            page = commentRepository.findByPostIdAndParentCommentIsNull(postId, pageable);
        } else {
            page = commentRepository.findByPostId(postId, pageable);
        }

        return PagedResponse.from(page.map(comment ->
                feedMapper.toCommentResponse(comment, commentRepository.countByParentCommentId(comment.getId()))
        ));
    }

    @Transactional
    public CommentResponse updateComment(
            Long postId,
            Long commentId,
            UpdateCommentRequest request,
            String currentEmail
    ) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Comment comment = findCommentForPostOrThrow(postId, commentId);
        feedAccessSupport.assertOwnerOrAdmin(comment.getAuthor().getId(), currentEmployee, "comment");

        comment.setContent(request.content().trim());
        Comment saved = commentRepository.save(comment);
        return feedMapper.toCommentResponse(saved, commentRepository.countByParentCommentId(saved.getId()));
    }

    @Transactional
    public void deleteComment(Long postId, Long commentId, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Comment comment = findCommentForPostOrThrow(postId, commentId);
        feedAccessSupport.assertOwnerOrAdmin(comment.getAuthor().getId(), currentEmployee, "comment");

        deleteCommentTree(postId, comment);
        commentRepository.flush();
    }

    private void deleteCommentTree(Long postId, Comment comment) {
        List<Comment> replies = commentRepository
                .findByPostIdAndParentCommentId(postId, comment.getId(), Pageable.unpaged())
                .getContent();
        for (Comment reply : replies) {
            deleteCommentTree(postId, reply);
        }
        commentRepository.delete(comment);
    }

    private Comment resolveParentComment(Long postId, Long parentCommentId) {
        if (parentCommentId == null) {
            return null;
        }
        Comment parent = commentRepository.findById(parentCommentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent comment not found with id: " + parentCommentId));
        if (!parent.getPost().getId().equals(postId)) {
            throw new BadRequestException("Parent comment does not belong to post " + postId);
        }
        return parent;
    }

    private Comment findCommentForPostOrThrow(Long postId, Long commentId) {
        if (!postRepository.existsById(postId)) {
            throw new ResourceNotFoundException("Post not found with id: " + postId);
        }
        return commentRepository.findByIdAndPostId(commentId, postId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comment " + commentId + " not found for post " + postId));
    }
}
