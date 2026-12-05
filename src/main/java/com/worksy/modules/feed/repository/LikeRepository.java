package com.worksy.modules.feed.repository;

import com.worksy.modules.feed.entity.Like;
import com.worksy.modules.feed.entity.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LikeRepository extends JpaRepository<Like, Long> {

    Optional<Like> findByPostIdAndEmployeeId(Long postId, Long employeeId);

    boolean existsByPostIdAndEmployeeId(Long postId, Long employeeId);

    long countByPostId(Long postId);

    long countByPostIdAndReactionType(Long postId, ReactionType reactionType);

    List<Like> findAllByPostId(Long postId);
}
