package com.library.controller;

import com.library.dto.AttendanceDtos;
import com.library.repository.UserRepository;
import com.library.service.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Student Attendance", description = "Library check-in, check-out, and date-range attendance history")
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final UserRepository userRepository;

    public AttendanceController(AttendanceService attendanceService, UserRepository userRepository) {
        this.attendanceService = attendanceService;
        this.userRepository = userRepository;
    }

    @PostMapping("/student/attendance/check-in")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Mark student library check-in (arrival time)")
    public ResponseEntity<AttendanceDtos.AttendanceResponse> checkIn(
            @RequestBody(required = false) AttendanceDtos.AttendanceMarkRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = getUserId(userDetails);
        return ResponseEntity.status(201).body(attendanceService.checkIn(userId, req != null ? req.remarks() : null));
    }

    @PostMapping("/student/attendance/check-out")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Mark student library check-out (departure time)")
    public ResponseEntity<AttendanceDtos.AttendanceResponse> checkOut(
            @RequestBody(required = false) AttendanceDtos.AttendanceMarkRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = getUserId(userDetails);
        return ResponseEntity.ok(attendanceService.checkOut(userId, req != null ? req.remarks() : null));
    }

    @GetMapping("/student/attendance")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get logged-in student attendance filtered by starting and ending dates")
    public ResponseEntity<List<AttendanceDtos.AttendanceResponse>> getMyAttendance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = getUserId(userDetails);
        return ResponseEntity.ok(attendanceService.getStudentAttendance(userId, from, to));
    }

    @GetMapping("/librarian/attendance")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Get all student attendance logs filtered by starting and ending dates")
    public ResponseEntity<List<AttendanceDtos.AttendanceResponse>> getAllAttendance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(attendanceService.getAllAttendance(from, to));
    }

    private Long getUserId(UserDetails ud) {
        return userRepository.findByEmailIgnoreCase(ud.getUsername()).orElseThrow().getId();
    }
}
