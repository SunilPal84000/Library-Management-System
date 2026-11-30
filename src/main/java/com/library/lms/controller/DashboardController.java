package com.library.lms.controller;

import com.library.lms.dto.DashboardDtos;
import com.library.lms.entity.LibrarySetting;
import com.library.lms.repository.LibrarySettingRepository;
import com.library.lms.repository.StudentRepository;
import com.library.lms.repository.UserRepository;
import com.library.lms.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Dashboards & Settings", description = "Role dashboards, activity audit, and library configuration")
public class DashboardController {

    private final DashboardService dashboardService;
    private final LibrarySettingRepository settingRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;

    public DashboardController(DashboardService dashboardService,
                               LibrarySettingRepository settingRepository,
                               UserRepository userRepository,
                               StudentRepository studentRepository) {
        this.dashboardService = dashboardService;
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
    }

    @GetMapping("/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get aggregate statistics for Admin dashboard")
    public ResponseEntity<DashboardDtos.AdminDashboardResponse> getAdminDashboard() {
        return ResponseEntity.ok(dashboardService.getAdminDashboard());
    }

    @GetMapping("/librarian/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Get circulation statistics for Librarian dashboard")
    public ResponseEntity<DashboardDtos.LibrarianDashboardResponse> getLibrarianDashboard() {
        return ResponseEntity.ok(dashboardService.getLibrarianDashboard());
    }

    @GetMapping("/student/dashboard")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get personalized metrics for Student portal")
    public ResponseEntity<DashboardDtos.StudentDashboardResponse> getStudentDashboard(@AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        return ResponseEntity.ok(dashboardService.getStudentDashboard(studentId));
    }

    @GetMapping("/admin/activity-logs")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "View audit activity logs")
    public ResponseEntity<List<DashboardDtos.ActivityLogResponse>> getActivityLogs() {
        return ResponseEntity.ok(dashboardService.getRecentActivityLogs());
    }

    @GetMapping("/admin/settings")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get all library settings")
    public ResponseEntity<List<LibrarySetting>> getSettings() {
        return ResponseEntity.ok(settingRepository.findAll());
    }

    @PutMapping("/admin/settings/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a specific library setting value")
    public ResponseEntity<LibrarySetting> updateSetting(@PathVariable String key, @RequestBody Map<String, String> body) {
        String value = body.get("value");
        var setting = settingRepository.findByKey(key)
                .orElseGet(() -> new LibrarySetting(key, value, "Custom setting"));
        setting.setValue(value);
        return ResponseEntity.ok(settingRepository.save(setting));
    }

    private Long getStudentProfileId(UserDetails ud) {
        Long userId = userRepository.findByEmailIgnoreCase(ud.getUsername()).orElseThrow().getId();
        return studentRepository.findByUserId(userId).orElseThrow().getId();
    }
}
