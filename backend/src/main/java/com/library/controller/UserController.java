package com.library.controller;

import com.library.dto.UserDtos;
import com.library.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Users & Profiles", description = "Student, Librarian, and Profile operations")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // ─── Student Self-Profile ────────────────────────────────────────

    @GetMapping("/student/profile")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get current student profile")
    public ResponseEntity<UserDtos.StudentResponse> getMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(userService.getStudentByEmail(userDetails.getUsername()));
    }

    @PutMapping("/student/profile")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Update current student profile")
    public ResponseEntity<UserDtos.StudentResponse> updateMyProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UserDtos.StudentUpdateRequest req) {
        var profile = userService.getStudentByEmail(userDetails.getUsername());
        return ResponseEntity.ok(userService.updateStudent(profile.id(), req));
    }

    // ─── Staff: Student Management ───────────────────────────────────

    @GetMapping("/librarian/students")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Search and list registered students")
    public ResponseEntity<List<UserDtos.StudentResponse>> getStudents(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(userService.getAllStudents(q));
    }

    @GetMapping("/librarian/students/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Get student profile by ID")
    public ResponseEntity<UserDtos.StudentResponse> getStudentById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getStudentById(id));
    }

    @PostMapping("/librarian/students")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Staff registration of a new student")
    public ResponseEntity<UserDtos.StudentResponse> createStudent(@Valid @RequestBody UserDtos.StudentCreateRequest req) {
        return ResponseEntity.status(201).body(userService.createStudent(req));
    }

    @PutMapping("/librarian/students/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Update student membership and profile details")
    public ResponseEntity<UserDtos.StudentResponse> updateStudent(@PathVariable Long id, @Valid @RequestBody UserDtos.StudentUpdateRequest req) {
        return ResponseEntity.ok(userService.updateStudent(id, req));
    }

    @DeleteMapping("/librarian/students/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Deactivate and suspend a student if no active book loans exist")
    public ResponseEntity<Void> deleteStudent(@PathVariable Long id) {
        userService.deleteStudent(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Admin: User, Role & Librarian Management ────────────────────

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all registered users across all roles")
    public ResponseEntity<List<UserDtos.UserSummaryResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/admin/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all available security roles")
    public ResponseEntity<List<UserDtos.RoleResponse>> getAllRoles() {
        return ResponseEntity.ok(userService.getAllRoles());
    }

    @PutMapping("/admin/users/{userId}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update roles assigned to a specific user")
    public ResponseEntity<UserDtos.UserSummaryResponse> updateUserRoles(
            @PathVariable Long userId,
            @Valid @RequestBody UserDtos.UpdateUserRolesRequest req) {
        return ResponseEntity.ok(userService.updateUserRoles(userId, req.roles()));
    }

    @GetMapping("/admin/librarians")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all librarians")
    public ResponseEntity<List<UserDtos.LibrarianResponse>> getLibrarians() {
        return ResponseEntity.ok(userService.getAllLibrarians());
    }

    @PostMapping("/admin/librarians")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new librarian staff account")
    public ResponseEntity<UserDtos.LibrarianResponse> createLibrarian(@Valid @RequestBody UserDtos.LibrarianCreateRequest req) {
        return ResponseEntity.status(201).body(userService.createLibrarian(req));
    }

    @PatchMapping("/admin/users/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activate or deactivate a user account")
    public ResponseEntity<Void> toggleUserStatus(@PathVariable Long userId, @RequestParam boolean active) {
        userService.toggleUserActive(userId, active);
        return ResponseEntity.noContent().build();
    }
}
