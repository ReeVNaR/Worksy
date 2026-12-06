package com.worksy.modules.messaging.repository;

import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.ChannelType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * JPA Criteria specifications enforcing channel visibility and search filters.
 */
public final class ChannelSpecifications {

    private ChannelSpecifications() {
    }

    public static Specification<Channel> visibleChannels(
            String search,
            ChannelType channelType,
            Long departmentId,
            Boolean archived,
            Long currentEmployeeId,
            Long currentDepartmentId,
            boolean isAdmin
    ) {
        Specification<Channel> spec = (root, query, cb) -> cb.conjunction();

        if (!isAdmin) {
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.equal(root.get("channelType"), ChannelType.PUBLIC),
                    cb.and(
                            cb.equal(root.get("channelType"), ChannelType.PRIVATE),
                            cb.equal(root.get("createdBy").get("id"), currentEmployeeId)
                    ),
                    currentDepartmentId != null
                            ? cb.and(
                            cb.equal(root.get("channelType"), ChannelType.DEPARTMENT),
                            cb.equal(root.get("department").get("id"), currentDepartmentId)
                    )
                            : cb.disjunction()
            ));
        }

        if (StringUtils.hasText(search)) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("slug")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern)
            ));
        }

        if (channelType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("channelType"), channelType));
        }

        if (departmentId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("department").get("id"), departmentId));
        }

        if (archived != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("archived"), archived));
        }

        return spec;
    }
}
