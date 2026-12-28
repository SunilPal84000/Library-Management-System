package com.library.controller;

import com.library.dto.IssueReturnDtos;
import com.library.entity.IssueStatus;
import com.library.repository.StudentRepository;
import com.library.repository.UserRepository;
import com.library.service.IssueReturnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Issue & Return", description = "Circulation, Borrowing, Returns, and Fine management")
public class IssueReturnController {

    private final IssueReturnService issueReturnService;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;

    public IssueReturnController(IssueReturnService issueReturnService,
                                  UserRepository userRepository,
                                  StudentRepository studentRepository) {
        this.issueReturnService = issueReturnService;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
    }

    // ─── Staff Operations ────────────────────────────────────────────

    @GetMapping("/librarian/issues")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "List all issue records optionally filtered by status")
    public ResponseEntity<List<IssueReturnDtos.BookIssueResponse>> getAllIssues(@RequestParam(required = false) IssueStatus status) {
        issueReturnService.syncOverdueFines();
        return ResponseEntity.ok(issueReturnService.getAllIssues(status));
    }

    @PostMapping("/librarian/issues")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Issue a book to a student")
    public ResponseEntity<IssueReturnDtos.BookIssueResponse> issueBook(
            @Valid @RequestBody IssueReturnDtos.IssueBookRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long staffId = getUserId(userDetails);
        return ResponseEntity.status(201).body(issueReturnService.issueBook(req, staffId));
    }

    @PostMapping("/librarian/issues/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Approve an existing student book request")
    public ResponseEntity<IssueReturnDtos.BookIssueResponse> approveRequest(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long staffId = getUserId(userDetails);
        return ResponseEntity.ok(issueReturnService.approveRequest(id, staffId));
    }

    @PostMapping("/librarian/issues/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Reject an existing student book request")
    public ResponseEntity<IssueReturnDtos.BookIssueResponse> rejectRequest(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(issueReturnService.rejectRequest(id, reason));
    }

    @PostMapping("/librarian/returns")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Accept returned book and assess overdue/damage fines")
    public ResponseEntity<IssueReturnDtos.BookReturnResponse> returnBook(
            @Valid @RequestBody IssueReturnDtos.ReturnBookRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long staffId = getUserId(userDetails);
        return ResponseEntity.ok(issueReturnService.returnBook(req, staffId));
    }

    @GetMapping("/librarian/returns")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "List all historical book return logs")
    public ResponseEntity<List<IssueReturnDtos.BookReturnResponse>> getAllReturns() {
        return ResponseEntity.ok(issueReturnService.getAllReturns());
    }

    @GetMapping("/librarian/fines")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "List all student fines and dues")
    public ResponseEntity<List<IssueReturnDtos.FineResponse>> getAllFines() {
        issueReturnService.syncOverdueFines();
        return ResponseEntity.ok(issueReturnService.getAllFines());
    }

    @GetMapping("/librarian/fines/calculate/{issueId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Calculate real-time overdue fine for an active issue")
    public ResponseEntity<IssueReturnDtos.FineCalculationResponse> calculateFine(@PathVariable Long issueId) {
        return ResponseEntity.ok(issueReturnService.calculateFineForIssue(issueId));
    }

    @PatchMapping("/librarian/fines/{id}/waive")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Waive an existing pending fine")
    public ResponseEntity<IssueReturnDtos.FineResponse> waiveFine(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(issueReturnService.waiveFine(id, reason));
    }

    // ─── Student Operations ──────────────────────────────────────────

    @PostMapping("/student/requests")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Student request to borrow an available book")
    public ResponseEntity<IssueReturnDtos.BookIssueResponse> requestBook(
            @Valid @RequestBody IssueReturnDtos.StudentRequestBookDto req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long studentUserId = getUserId(userDetails);
        return ResponseEntity.status(201).body(issueReturnService.requestBook(req, studentUserId));
    }

    @GetMapping("/student/my-books")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get list of all current and historical books for logged-in student")
    public ResponseEntity<List<IssueReturnDtos.BookIssueResponse>> getMyBooks(@AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        issueReturnService.syncOverdueFinesForStudent(studentId);
        return ResponseEntity.ok(issueReturnService.getIssuesForStudent(studentId));
    }

    @PostMapping("/student/issues/{id}/reissue")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Reissue/renew an active non-overdue book loan for logged-in student")
    public ResponseEntity<IssueReturnDtos.BookIssueResponse> reissueMyBook(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long studentUserId = getUserId(userDetails);
        return ResponseEntity.ok(issueReturnService.reissueBookForStudent(id, studentUserId));
    }

    @GetMapping("/student/my-fines")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get pending and cleared fines for logged-in student")
    public ResponseEntity<List<IssueReturnDtos.FineResponse>> getMyFines(@AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        issueReturnService.syncOverdueFinesForStudent(studentId);
        return ResponseEntity.ok(issueReturnService.getFinesForStudent(studentId));
    }

    private Long getUserId(UserDetails ud) {
        return userRepository.findByEmailIgnoreCase(ud.getUsername()).orElseThrow().getId();
    }

    private Long getStudentProfileId(UserDetails ud) {
        Long userId = getUserId(ud);
        return studentRepository.findByUserId(userId).orElseThrow().getId();
    }
}
