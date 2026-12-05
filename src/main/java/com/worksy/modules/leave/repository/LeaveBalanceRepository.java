package com.worksy.modules.leave.repository;

import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeAndYear(Long employeeId, LeaveType leaveType, int year);

    List<LeaveBalance> findByEmployeeIdAndYearOrderByLeaveTypeAsc(Long employeeId, int year);
}
