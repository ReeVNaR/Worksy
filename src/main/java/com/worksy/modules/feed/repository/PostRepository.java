package com.worksy.modules.feed.repository;

import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.PostType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long>, JpaSpecificationExecutor<Post> {

    @EntityGraph(attributePaths = {"author", "department"})
    Optional<Post> findWithDetailsById(Long id);

    Page<Post> findByAuthorId(Long authorId, Pageable pageable);

    Page<Post> findByPostType(PostType postType, Pageable pageable);

    Page<Post> findByDepartmentId(Long departmentId, Pageable pageable);
}
