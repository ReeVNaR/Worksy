package com.worksy.modules.attendance.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.modules.attendance.dto.AttendanceHistoryResponse;
import com.worksy.modules.attendance.dto.AttendanceResponse;
import com.worksy.modules.attendance.dto.ClockInRequest;
import com.worksy.modules.attendance.dto.ClockOutRequest;
import com.worksy.modules.attendance.service.AttendanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for employee attendance clock-in/clock-out and team attendance views.
 */
@RestController
@RequestMapping("/api/v1/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/clock-in")
    public ResponseEntity<ApiResponse<AttendanceResponse>> clockIn(
            @Valid @RequestBody(required = false) ClockInRequest request,
            Authentication authentication
    ) {
        AttendanceResponse response = attendanceService.clockIn(authentication.getName(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Clocked in successfully", response));
    }

    @PostMapping("/clock-out")
    public ResponseEntity<ApiResponse<AttendanceResponse>> clockOut(
            @Valid @RequestBody(required = false) ClockOutRequest request,
            Authentication authentication
    ) {
        AttendanceResponse response = attendanceService.clockOut(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok("Clocked out successfully", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AttendanceHistoryResponse>> getMyAttendance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                attendanceService.getMyAttendance(authentication.getName(), from, to)));
    }

    @GetMapping("/team")
    public ResponseEntity<ApiResponse<List<AttendanceResponse>>> getTeamAttendance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                attendanceService.getTeamAttendance(authentication.getName(), date)));
    }
}
