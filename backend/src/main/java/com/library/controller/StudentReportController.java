package com.library.controller;

import com.library.dto.AttendanceDtos;
import com.library.dto.StudentReportDtos;
import com.library.repository.UserRepository;
import com.library.service.StudentReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
@Tag(name = "Student Daily & Monthly Reports", description = "Daily attendance & study reports, monthly summaries, homework & test marks")
public class StudentReportController {

    private final StudentReportService studentReportService;
    private final UserRepository userRepository;

    public StudentReportController(StudentReportService studentReportService, UserRepository userRepository) {
        this.studentReportService = studentReportService;
        this.userRepository = userRepository;
    }

    // ─── Student Self-Service Report & Study Log Endpoints ───────────

    @GetMapping("/student/reports/daily")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get logged-in student Daily Attendance & Study Report")
    public ResponseEntity<StudentReportDtos.DailyStudentReportResponse> getMyDailyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(studentReportService.getDailyReportForStudentUser(getUserId(userDetails), date));
    }

    @GetMapping("/student/reports/monthly")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get logged-in student Monthly Attendance & Study Summary Report")
    public ResponseEntity<StudentReportDtos.MonthlyStudentReportResponse> getMyMonthlyReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(studentReportService.getMonthlyReportForStudentUser(getUserId(userDetails), year, month));
    }

    @PostMapping("/student/study-logs")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Record a student study session, homework completion, or self-test score")
    public ResponseEntity<StudentReportDtos.StudyLogResponse> createMyStudyLog(
            @Valid @RequestBody StudentReportDtos.CreateStudyLogRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(201).body(
                studentReportService.createStudyLogForStudentUser(getUserId(userDetails), request)
        );
    }

    @DeleteMapping("/student/study-logs/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Delete logged-in student's own study log entry")
    public ResponseEntity<Void> deleteMyStudyLog(@PathVariable Long id,
                                                 @AuthenticationPrincipal UserDetails userDetails) {
        studentReportService.deleteStudyLog(id, getUserId(userDetails), false);
        return ResponseEntity.noContent().build();
    }

    // ─── Admin Student Report & Study Management Endpoints ───────────

    @GetMapping("/admin/students/{studentId}/reports/daily")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin view of a student's Daily Attendance & Study Report")
    public ResponseEntity<StudentReportDtos.DailyStudentReportResponse> getAdminDailyReport(
            @PathVariable Long studentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(studentReportService.getDailyReportByStudentId(studentId, date));
    }

    @GetMapping("/admin/students/{studentId}/reports/monthly")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin view of a student's Monthly Attendance & Study Summary Report")
    public ResponseEntity<StudentReportDtos.MonthlyStudentReportResponse> getAdminMonthlyReport(
            @PathVariable Long studentId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return ResponseEntity.ok(studentReportService.getMonthlyReportByStudentId(studentId, year, month));
    }

    @PostMapping("/admin/students/{studentId}/study-logs")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin adds study time, homework, test marks & performance rating for a student")
    public ResponseEntity<StudentReportDtos.StudyLogResponse> createAdminStudyLog(
            @PathVariable Long studentId,
            @Valid @RequestBody StudentReportDtos.CreateStudyLogRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(201).body(
                studentReportService.createStudyLogForStudentId(studentId, getUserId(userDetails), request)
        );
    }

    @PostMapping("/admin/students/{studentId}/attendance")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin records student attendance for a date")
    public ResponseEntity<AttendanceDtos.AttendanceResponse> markStudentAttendance(
            @PathVariable Long studentId,
            @Valid @RequestBody StudentReportDtos.AdminAttendanceMarkRequest request) {
        return ResponseEntity.status(201).body(studentReportService.markAttendanceByAdmin(studentId, request));
    }

    @DeleteMapping("/admin/study-logs/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin deletes any student study log entry")
    public ResponseEntity<Void> deleteAdminStudyLog(@PathVariable Long id,
                                                    @AuthenticationPrincipal UserDetails userDetails) {
        studentReportService.deleteStudyLog(id, getUserId(userDetails), true);
        return ResponseEntity.noContent().build();
    }

    private Long getUserId(UserDetails ud) {
        return userRepository.findByEmailIgnoreCase(ud.getUsername()).orElseThrow().getId();
    }
}
