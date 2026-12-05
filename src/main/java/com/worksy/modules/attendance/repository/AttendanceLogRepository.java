package com.worksy.modules.attendance.repository;

import com.worksy.modules.attendance.entity.AttendanceLog;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceLogRepository extends JpaRepository<AttendanceLog, Long> {

    boolean existsByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    @EntityGraph(attributePaths = {"employee", "employee.department"})
    Optional<AttendanceLog> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    @EntityGraph(attributePaths = {"employee", "employee.department"})
    List<AttendanceLog> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(
            Long employeeId,
            LocalDate from,
            LocalDate to
    );

    @EntityGraph(attributePaths = {"employee", "employee.department"})
    List<AttendanceLog> findByWorkDateAndEmployeeManagerIdOrderByEmployeeFirstNameAsc(
            LocalDate workDate,
            Long managerId
    );

    @EntityGraph(attributePaths = {"employee", "employee.department"})
    List<AttendanceLog> findByWorkDateAndEmployeeDepartmentIdOrderByEmployeeFirstNameAsc(
            LocalDate workDate,
            Long departmentId
    );

    @EntityGraph(attributePaths = {"employee", "employee.department"})
    List<AttendanceLog> findByWorkDateOrderByEmployeeFirstNameAsc(LocalDate workDate);
}
