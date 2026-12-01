package com.library.controller;

import com.library.dto.IssueReturnDtos;
import com.library.dto.ReportDtos;
import com.library.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
@Tag(name = "Reports & Exports", description = "Collection reports, circulation analytics, overdue tracking, and CSV/PDF exports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/daily-collection")
    @Operation(summary = "Get daily payment collection summary for a specific date (defaults to today)")
    public ResponseEntity<ReportDtos.DailyCollectionReport> getDailyCollection(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(reportService.getDailyCollectionReport(date));
    }

    @GetMapping("/monthly-collection")
    @Operation(summary = "Get monthly payment collection breakdown by payment method, type, and day")
    public ResponseEntity<ReportDtos.MonthlyCollectionReport> getMonthlyCollection(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        LocalDate now = LocalDate.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        return ResponseEntity.ok(reportService.getMonthlyCollectionReport(targetYear, targetMonth));
    }

    @GetMapping("/book-issues")
    @Operation(summary = "Get book issue report optionally filtered by date range")
    public ResponseEntity<List<IssueReturnDtos.BookIssueResponse>> getBookIssuesReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.getBookIssuesReport(from, to));
    }

    @GetMapping("/book-returns")
    @Operation(summary = "Get book return and fine assessment report optionally filtered by date range")
    public ResponseEntity<List<IssueReturnDtos.BookReturnResponse>> getBookReturnsReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(reportService.getBookReturnsReport(from, to));
    }

    @GetMapping("/overdue")
    @Operation(summary = "Get all currently overdue books with accrued late fines")
    public ResponseEntity<List<IssueReturnDtos.BookIssueResponse>> getOverdueReport() {
        return ResponseEntity.ok(reportService.getOverdueReport());
    }

    @GetMapping("/students")
    @Operation(summary = "Get student membership, active loans, fines, and payment summary report")
    public ResponseEntity<List<ReportDtos.StudentActivityReport>> getStudentReports() {
        return ResponseEntity.ok(reportService.getStudentReports());
    }

    @GetMapping("/export/{type}/csv")
    @Operation(summary = "Export report as downloadable CSV (types: books, issues, returns, overdue, payments, students)")
    public ResponseEntity<byte[]> exportCsv(@PathVariable String type) {
        byte[] csvBytes = reportService.exportCsv(type);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDispositionFormData("attachment", "library-" + type.toLowerCase() + "-report.csv");
        return ResponseEntity.ok().headers(headers).body(csvBytes);
    }

    @GetMapping("/export/{type}/pdf")
    @Operation(summary = "Export report as downloadable PDF (types: daily-collection, overdue, issues, payments)")
    public ResponseEntity<byte[]> exportPdf(@PathVariable String type) {
        byte[] pdfBytes = reportService.exportPdf(type);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "library-" + type.toLowerCase() + "-report.pdf");
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
