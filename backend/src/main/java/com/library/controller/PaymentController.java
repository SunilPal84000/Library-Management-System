package com.library.controller;

import com.library.dto.PaymentDtos;
import com.library.entity.PaymentStatus;
import com.library.entity.Receipt;
import com.library.exception.BadRequestException;
import com.library.repository.StudentRepository;
import com.library.repository.UserRepository;
import com.library.service.PaymentService;
import com.library.service.PdfReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Payments & Receipts", description = "Fee payments, manual receipts, and PDF generation")
public class PaymentController {

    private final PaymentService paymentService;
    private final PdfReceiptService pdfReceiptService;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;

    public PaymentController(PaymentService paymentService, PdfReceiptService pdfReceiptService,
                             UserRepository userRepository, StudentRepository studentRepository) {
        this.paymentService = paymentService;
        this.pdfReceiptService = pdfReceiptService;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
    }

    @PostMapping("/librarian/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Record a cash, UPI or manual payment and issue a paid receipt")
    public ResponseEntity<PaymentDtos.PaymentResponse> recordPayment(
            @Valid @RequestBody PaymentDtos.RecordPaymentRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long staffId = getUserId(userDetails);
        return ResponseEntity.status(201).body(paymentService.recordPayment(req, staffId));
    }

    @GetMapping("/librarian/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Get list of all system payments")
    public ResponseEntity<List<PaymentDtos.PaymentResponse>> getAllPayments() {
        return ResponseEntity.ok(paymentService.getAllPayments());
    }

    @GetMapping("/librarian/receipts")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "List all issued payment receipts")
    public ResponseEntity<List<PaymentDtos.ReceiptResponse>> getAllReceipts() {
        return ResponseEntity.ok(paymentService.getAllReceipts());
    }

    @GetMapping("/student/my-payments")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get list of payments made by logged-in student")
    public ResponseEntity<List<PaymentDtos.PaymentResponse>> getMyPayments(@AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        return ResponseEntity.ok(paymentService.getPaymentsForStudent(studentId));
    }

    @GetMapping("/student/my-receipts")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get list of receipts issued for logged-in student")
    public ResponseEntity<List<PaymentDtos.ReceiptResponse>> getMyReceipts(@AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        return ResponseEntity.ok(paymentService.getReceiptsForStudent(studentId));
    }

    @GetMapping("/receipts/verify/{receiptNumber}")
    @Operation(summary = "Verify paid status and authenticity of a receipt by receipt number")
    public ResponseEntity<PaymentDtos.ReceiptResponse> verifyReceipt(@PathVariable String receiptNumber) {
        return ResponseEntity.ok(paymentService.verifyReceiptByNumber(receiptNumber));
    }

    @GetMapping("/receipts/{id}/pdf")
    @Operation(summary = "Download verified PDF receipt")
    public ResponseEntity<byte[]> downloadPdfReceipt(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Receipt receipt = paymentService.getReceiptEntity(id);
        if (receipt.getPayment().getStatus() != PaymentStatus.SUCCESS) {
            throw new BadRequestException("Cannot generate paid receipt: payment status is " + receipt.getPayment().getStatus());
        }

        // Security authorization check for student role
        boolean isStudent = userDetails.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT"));
        if (isStudent) {
            Long studentId = getStudentProfileId(userDetails);
            if (!receipt.getPayment().getStudent().getId().equals(studentId)) {
                return ResponseEntity.status(403).build();
            }
        }

        byte[] pdfBytes = pdfReceiptService.generateReceiptPdf(receipt);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", receipt.getReceiptNumber() + ".pdf");

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }

    private Long getUserId(UserDetails ud) {
        return userRepository.findByEmailIgnoreCase(ud.getUsername()).orElseThrow().getId();
    }

    private Long getStudentProfileId(UserDetails ud) {
        Long userId = getUserId(ud);
        return studentRepository.findByUserId(userId).orElseThrow().getId();
    }
}
