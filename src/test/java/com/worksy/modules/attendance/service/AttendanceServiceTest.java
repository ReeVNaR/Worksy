package com.worksy.modules.attendance.service;

import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.modules.attendance.dto.AttendanceResponse;
import com.worksy.modules.attendance.dto.ClockInRequest;
import com.worksy.modules.attendance.dto.ClockOutRequest;
import com.worksy.modules.attendance.entity.AttendanceLog;
import com.worksy.modules.attendance.entity.AttendanceStatus;
import com.worksy.modules.attendance.entity.WorkMode;
import com.worksy.modules.attendance.repository.AttendanceLogRepository;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    @Mock
    private AttendanceLogRepository attendanceLogRepository;
    @Mock
    private EmployeeRepository employeeRepository;

    private AttendanceService attendanceService;
    private Employee employee;

    @BeforeEach
    void setUp() {
        attendanceService = new AttendanceService(attendanceLogRepository, employeeRepository);
        Department eng = Department.builder().name("Engineering").code("ENG").build();
        eng.setId(1L);
        Role role = Role.builder().name("EMPLOYEE").build();
        role.setId(1L);
        employee = Employee.builder()
                .employeeCode("EMP-1")
                .firstName("Ava")
                .lastName("Patel")
                .email("ava@worksy.com")
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(eng)
                .role(role)
                .build();
        employee.setId(10L);
    }

    @Test
    void clockIn_preventsDoubleClockInOnSameDate() {
        LocalDate today = LocalDate.now();
        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com")).thenReturn(Optional.of(employee));
        when(attendanceLogRepository.existsByEmployeeIdAndWorkDate(10L, today)).thenReturn(true);

        assertThatThrownBy(() -> attendanceService.clockIn("ava@worksy.com", new ClockInRequest(WorkMode.REMOTE, today)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void clockOut_rejectsMissingClockInWith400() {
        LocalDate today = LocalDate.now();
        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com")).thenReturn(Optional.of(employee));
        when(attendanceLogRepository.findByEmployeeIdAndWorkDate(10L, today)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.clockOut("ava@worksy.com", new ClockOutRequest(today)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void clockOut_computesMinutesAndMarksHalfDayWhenUnderFourHours() {
        LocalDate today = LocalDate.now();
        AttendanceLog log = AttendanceLog.builder()
                .employee(employee)
                .workDate(today)
                .clockInAt(Instant.now().minus(2, ChronoUnit.HOURS))
                .workMode(WorkMode.HYBRID)
                .status(AttendanceStatus.PRESENT)
                .build();
        log.setId(20L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com")).thenReturn(Optional.of(employee));
        when(attendanceLogRepository.findByEmployeeIdAndWorkDate(10L, today)).thenReturn(Optional.of(log));
        when(attendanceLogRepository.save(any(AttendanceLog.class))).thenAnswer(inv -> inv.getArgument(0));

        AttendanceResponse response = attendanceService.clockOut("ava@worksy.com", new ClockOutRequest(today));

        assertThat(response.totalMinutes()).isBetween(119, 121);
        assertThat(response.status()).isEqualTo(AttendanceStatus.HALF_DAY);
    }

    @Test
    void getTeamAttendance_forbidsIndividualContributorWithoutReports() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("ava@worksy.com")).thenReturn(Optional.of(employee));
        when(employeeRepository.existsByManagerId(10L)).thenReturn(false);

        assertThatThrownBy(() -> attendanceService.getTeamAttendance("ava@worksy.com", LocalDate.now()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
