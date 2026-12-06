package com.worksy.modules.messaging.repository;

import com.worksy.modules.messaging.entity.Channel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface ChannelRepository extends JpaRepository<Channel, Long>, JpaSpecificationExecutor<Channel> {

    @EntityGraph(attributePaths = {"department", "createdBy"})
    Optional<Channel> findWithDetailsById(Long id);

    boolean existsBySlugIgnoreCase(String slug);
}
