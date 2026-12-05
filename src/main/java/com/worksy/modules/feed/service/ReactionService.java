package com.worksy.modules.feed.service;

import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.feed.dto.ReactionSummaryResponse;
import com.worksy.modules.feed.entity.Like;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.ReactionType;
import com.worksy.modules.feed.mapper.FeedMapper;
import com.worksy.modules.feed.repository.LikeRepository;
import com.worksy.modules.feed.repository.PostRepository;
import com.worksy.modules.organization.entity.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business service for post reactions, enforcing one reaction per employee per post.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReactionService {

    private final LikeRepository likeRepository;
    private final PostRepository postRepository;
    private final FeedAccessSupport feedAccessSupport;
    private final FeedMapper feedMapper;

    @Transactional
    public ReactionSummaryResponse addReaction(Long postId, ReactionType requestedType, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = findPostOrThrow(postId);

        if (likeRepository.existsByPostIdAndEmployeeId(postId, currentEmployee.getId())) {
            throw new ConflictException("Employee has already reacted to post " + postId);
        }

        ReactionType reactionType = requestedType != null ? requestedType : ReactionType.LIKE;
        Like like = Like.builder()
                .post(post)
                .employee(currentEmployee)
                .reactionType(reactionType)
                .build();
        likeRepository.save(like);

        return buildSummary(postId, currentEmployee.getId());
    }

    @Transactional
    public ReactionSummaryResponse upsertReaction(Long postId, ReactionType requestedType, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        Post post = findPostOrThrow(postId);
        ReactionType reactionType = requestedType != null ? requestedType : ReactionType.LIKE;

        Like like = likeRepository.findByPostIdAndEmployeeId(postId, currentEmployee.getId())
                .orElseGet(() -> Like.builder()
                        .post(post)
                        .employee(currentEmployee)
                        .build());
        like.setReactionType(reactionType);
        likeRepository.save(like);

        return buildSummary(postId, currentEmployee.getId());
    }

    @Transactional
    public ReactionSummaryResponse removeReaction(Long postId, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        if (!postRepository.existsById(postId)) {
            throw new ResourceNotFoundException("Post not found with id: " + postId);
        }

        Like like = likeRepository.findByPostIdAndEmployeeId(postId, currentEmployee.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Reaction not found for current employee on post " + postId));
        likeRepository.delete(like);
        likeRepository.flush();

        return buildSummary(postId, currentEmployee.getId());
    }

    public ReactionSummaryResponse getReactionSummary(Long postId, String currentEmail) {
        Employee currentEmployee = feedAccessSupport.resolveCurrentEmployee(currentEmail);
        if (!postRepository.existsById(postId)) {
            throw new ResourceNotFoundException("Post not found with id: " + postId);
        }
        return buildSummary(postId, currentEmployee.getId());
    }

    private Post findPostOrThrow(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }

    private ReactionSummaryResponse buildSummary(Long postId, Long currentEmployeeId) {
        return feedMapper.toReactionSummary(postId, likeRepository.findAllByPostId(postId), currentEmployeeId);
    }
}
