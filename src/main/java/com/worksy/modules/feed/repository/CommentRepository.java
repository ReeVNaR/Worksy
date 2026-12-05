package com.worksy.modules.feed.repository;

import com.worksy.modules.feed.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @EntityGraph(attributePaths = {"author", "parentComment"})
    Page<Comment> findByPostId(Long postId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "parentComment"})
    Page<Comment> findByPostIdAndParentCommentIsNull(Long postId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "parentComment"})
    Page<Comment> findByPostIdAndParentCommentId(Long postId, Long parentCommentId, Pageable pageable);

    @EntityGraph(attributePaths = {"author", "parentComment", "post"})
    Optional<Comment> findByIdAndPostId(Long id, Long postId);

    long countByPostId(Long postId);

    long countByParentCommentId(Long parentCommentId);
}
