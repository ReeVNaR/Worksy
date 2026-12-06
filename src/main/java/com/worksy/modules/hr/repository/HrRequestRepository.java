package com.worksy.modules.hr.repository;

import com.worksy.modules.hr.entity.HrRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface HrRequestRepository extends JpaRepository<HrRequest, Long>, JpaSpecificationExecutor<HrRequest> {

    @EntityGraph(attributePaths = {"employee", "reviewer", "employee.department"})
    Optional<HrRequest> findWithDetailsById(Long id);

    boolean existsByRequestNumber(String requestNumber);
}
