package com.worksy.modules.feed.mapper;

import com.worksy.modules.feed.dto.CommentResponse;
import com.worksy.modules.feed.dto.PostResponse;
import com.worksy.modules.feed.dto.ReactionSummaryResponse;
import com.worksy.modules.feed.entity.Comment;
import com.worksy.modules.feed.entity.Like;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.ReactionType;
import com.worksy.modules.organization.dto.EmployeeResponse;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Maps feed JPA entities and reaction aggregates to REST response DTOs.
 */
@Component
public class FeedMapper {

    public PostResponse toPostResponse(
            Post post,
            long commentCount,
            List<Like> likes,
            Long currentEmployeeId
    ) {
        ReactionSummaryResponse summary = toReactionSummary(post.getId(), likes, currentEmployeeId);
        Department department = post.getDepartment();

        return PostResponse.builder()
                .id(post.getId())
                .title(post.getTitle())
                .content(post.getContent())
                .postType(post.getPostType())
                .pinned(post.isPinned())
                .author(toAuthorSummary(post.getAuthor()))
                .department(department == null ? null : EmployeeResponse.DepartmentSummary.builder()
                        .id(department.getId())
                        .name(department.getName())
                        .code(department.getCode())
                        .build())
                .commentCount(commentCount)
                .reactionCount(summary.totalCount())
                .reactionCountsByType(summary.countsByType())
                .reactedByCurrentEmployee(summary.reactedByCurrentEmployee())
                .currentEmployeeReaction(summary.currentEmployeeReaction())
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }

    public CommentResponse toCommentResponse(Comment comment, long replyCount) {
        return CommentResponse.builder()
                .id(comment.getId())
                .postId(comment.getPost().getId())
                .parentCommentId(comment.getParentComment() != null ? comment.getParentComment().getId() : null)
                .content(comment.getContent())
                .author(toAuthorSummary(comment.getAuthor()))
                .replyCount(replyCount)
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .build();
    }

    public ReactionSummaryResponse toReactionSummary(Long postId, List<Like> likes, Long currentEmployeeId) {
        Map<ReactionType, Long> countsByType = new EnumMap<>(ReactionType.class);
        ReactionType currentReaction = null;

        for (Like like : likes) {
            countsByType.merge(like.getReactionType(), 1L, Long::sum);
            if (currentEmployeeId != null && like.getEmployee().getId().equals(currentEmployeeId)) {
                currentReaction = like.getReactionType();
            }
        }

        return ReactionSummaryResponse.builder()
                .postId(postId)
                .totalCount(likes.size())
                .countsByType(countsByType)
                .reactedByCurrentEmployee(currentReaction != null)
                .currentEmployeeReaction(currentReaction)
                .build();
    }

    private PostResponse.AuthorSummary toAuthorSummary(Employee author) {
        return PostResponse.AuthorSummary.builder()
                .id(author.getId())
                .employeeCode(author.getEmployeeCode())
                .fullName(author.getFirstName() + " " + author.getLastName())
                .jobTitle(author.getJobTitle())
                .build();
    }
}
