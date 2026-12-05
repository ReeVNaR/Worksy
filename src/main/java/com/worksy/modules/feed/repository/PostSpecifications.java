package com.worksy.modules.feed.repository;

import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.PostType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * JPA Criteria specifications for filtering the social feed at the database level.
 */
public final class PostSpecifications {

    private PostSpecifications() {
    }

    public static Specification<Post> withFilters(
            String search,
            PostType postType,
            Long departmentId,
            Long authorId,
            Boolean pinned
    ) {
        Specification<Post> spec = (root, query, cb) -> cb.conjunction();

        if (StringUtils.hasText(search)) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("content")), pattern)
            ));
        }

        if (postType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("postType"), postType));
        }

        if (departmentId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }

        if (authorId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("author").get("id"), authorId));
        }

        if (pinned != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("pinned"), pinned));
        }

        return spec;
    }
}
