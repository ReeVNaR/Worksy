package com.worksy.modules.attendance.service;

import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.attendance.dto.AttendanceHistoryResponse;
import com.worksy.modules.attendance.dto.AttendanceResponse;
import com.worksy.modules.attendance.dto.ClockInRequest;
import com.worksy.modules.attendance.dto.ClockOutRequest;
import com.worksy.modules.attendance.entity.AttendanceLog;
import com.worksy.modules.attendance.entity.AttendanceStatus;
import com.worksy.modules.attendance.entity.WorkMode;
import com.worksy.modules.attendance.repository.AttendanceLogRepository;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Business service for employee daily clock-in/clock-out tracking and team attendance views.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttendanceService {

    private static final LocalTime LATE_THRESHOLD = LocalTime.of(9, 30);
    private static final int HALF_DAY_MINUTES_THRESHOLD = 240;

    private final AttendanceLogRepository attendanceLogRepository;
    private final EmployeeRepository employeeRepository;

    @Transactional
    public AttendanceResponse clockIn(String currentEmail, ClockInRequest request) {
        Employee employee = resolveEmployee(currentEmail);
        LocalDate workDate = request != null && request.workDate() != null
                ? request.workDate()
                : LocalDate.now();

        if (attendanceLogRepository.existsByEmployeeIdAndWorkDate(employee.getId(), workDate)) {
            throw new ConflictException("Attendance already clocked in for " + workDate);
        }

        Instant now = Instant.now();
        WorkMode mode = request != null && request.workMode() != null ? request.workMode() : WorkMode.OFFICE;
        LocalTime localTime = LocalTime.ofInstant(now, ZoneId.systemDefault());
        AttendanceStatus status = localTime.isAfter(LATE_THRESHOLD)
                ? AttendanceStatus.LATE
                : AttendanceStatus.PRESENT;

        AttendanceLog saved = attendanceLogRepository.save(AttendanceLog.builder()
                .employee(employee)
                .workDate(workDate)
                .clockInAt(now)
                .workMode(mode)
                .status(status)
                .build());

        return toResponse(saved);
    }

    @Transactional
    public AttendanceResponse clockOut(String currentEmail, ClockOutRequest request) {
        Employee employee = resolveEmployee(currentEmail);
        LocalDate workDate = request != null && request.workDate() != null
                ? request.workDate()
                : LocalDate.now();

        AttendanceLog log = attendanceLogRepository.findByEmployeeIdAndWorkDate(employee.getId(), workDate)
                .orElseThrow(() -> new BadRequestException("No active clock-in found for " + workDate));

        if (log.getClockOutAt() != null) {
            throw new BadRequestException("Already clocked out for " + workDate);
        }

        Instant clockOutAt = Instant.now();
        int totalMinutes = (int) Math.max(0, Duration.between(log.getClockInAt(), clockOutAt).toMinutes());

        log.setClockOutAt(clockOutAt);
        log.setTotalMinutes(totalMinutes);
        if (totalMinutes < HALF_DAY_MINUTES_THRESHOLD) {
            log.setStatus(AttendanceStatus.HALF_DAY);
        }

        AttendanceLog saved = attendanceLogRepository.save(log);
        return toResponse(saved);
    }

    public AttendanceHistoryResponse getMyAttendance(String currentEmail, LocalDate from, LocalDate to) {
        Employee employee = resolveEmployee(currentEmail);
        LocalDate start = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null ? to : start.withDayOfMonth(start.lengthOfMonth());
        if (end.isBefore(start)) {
            throw new BadRequestException("End date must be on or after start date");
        }

        List<AttendanceLog> logs = attendanceLogRepository
                .findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(employee.getId(), start, end);

        long present = logs.stream().filter(l -> l.getStatus() == AttendanceStatus.PRESENT).count();
        long late = logs.stream().filter(l -> l.getStatus() == AttendanceStatus.LATE).count();
        long halfDay = logs.stream().filter(l -> l.getStatus() == AttendanceStatus.HALF_DAY).count();
        long totalMinutes = logs.stream()
                .mapToLong(l -> l.getTotalMinutes() != null ? l.getTotalMinutes() : 0L)
                .sum();

        return AttendanceHistoryResponse.builder()
                .from(start)
                .to(end)
                .totalDays(logs.size())
                .presentDays(present)
                .lateDays(late)
                .halfDays(halfDay)
                .totalMinutes(totalMinutes)
                .logs(logs.stream().map(this::toResponse).toList())
                .build();
    }

    public List<AttendanceResponse> getTeamAttendance(String currentEmail, LocalDate date) {
        Employee current = resolveEmployee(currentEmail);
        LocalDate targetDate = date != null ? date : LocalDate.now();
        String role = normalizedRoleName(current);

        if ("ADMIN".equals(role) || "HR_MANAGER".equals(role)) {
            return attendanceLogRepository.findByWorkDateOrderByEmployeeFirstNameAsc(targetDate)
                    .stream().map(this::toResponse).toList();
        }

        if ("DEPT_MANAGER".equals(role) || "MANAGER".equals(role)) {
            Map<Long, AttendanceLog> combined = new LinkedHashMap<>();
            attendanceLogRepository.findByWorkDateAndEmployeeManagerIdOrderByEmployeeFirstNameAsc(
                    targetDate, current.getId()).forEach(log -> combined.put(log.getId(), log));
            attendanceLogRepository.findByWorkDateAndEmployeeDepartmentIdOrderByEmployeeFirstNameAsc(
                    targetDate, current.getDepartment().getId()).forEach(log -> combined.put(log.getId(), log));
            return combined.values().stream().map(this::toResponse).toList();
        }

        if (employeeRepository.existsByManagerId(current.getId())) {
            return attendanceLogRepository.findByWorkDateAndEmployeeManagerIdOrderByEmployeeFirstNameAsc(
                    targetDate, current.getId()).stream().map(this::toResponse).toList();
        }

        throw new AccessDeniedException("You are not authorized to view team attendance");
    }

    private Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    private String normalizedRoleName(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase();
        return raw.startsWith("ROLE_") ? raw.substring(5) : raw;
    }

    private AttendanceResponse toResponse(AttendanceLog log) {
        Employee emp = log.getEmployee();
        return AttendanceResponse.builder()
                .id(log.getId())
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFirstName() + " " + emp.getLastName())
                .departmentCode(emp.getDepartment().getCode())
                .workDate(log.getWorkDate())
                .clockInAt(log.getClockInAt())
                .clockOutAt(log.getClockOutAt())
                .workMode(log.getWorkMode())
                .totalMinutes(log.getTotalMinutes())
                .status(log.getStatus())
                .build();
    }
}
