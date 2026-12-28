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

    @GetMapping("/payments/gateway-status")
    @Operation(summary = "Check whether real online payment gateway credentials are configured")
    public ResponseEntity<PaymentDtos.GatewayStatusResponse> getGatewayStatus() {
        return ResponseEntity.ok(paymentService.getGatewayStatus());
    }

    @GetMapping("/payments/upi-qr-config")
    @Operation(summary = "Get configured library UPI ID and payee name for QR code payments")
    public ResponseEntity<PaymentDtos.UpiQrConfigResponse> getUpiQrConfig() {
        return ResponseEntity.ok(paymentService.getUpiQrConfig());
    }

    @PostMapping("/student/upi-payments")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Submit a student UPI QR payment UTR as PENDING for staff/admin verification")
    public ResponseEntity<PaymentDtos.PaymentResponse> submitStudentUpiPayment(
            @Valid @RequestBody PaymentDtos.StudentUpiSubmitRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long studentId = getStudentProfileId(userDetails);
        return ResponseEntity.status(201).body(paymentService.submitStudentUpiPayment(studentId, req));
    }

    @PostMapping("/payments/gateway/order")
    @Operation(summary = "Initiate a PENDING online payment order when gateway credentials are configured")
    public ResponseEntity<PaymentDtos.GatewayOrderResponse> createGatewayOrder(
            @Valid @RequestBody PaymentDtos.CreateGatewayOrderRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        boolean isStudent = userDetails.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STUDENT"));
        if (isStudent && !getStudentProfileId(userDetails).equals(req.studentId())) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.status(201).body(paymentService.createGatewayOrder(req, getUserId(userDetails)));
    }

    @PostMapping("/payments/gateway/verify")
    @Operation(summary = "Verify cryptographic payment gateway signature before marking payment SUCCESS and issuing receipt")
    public ResponseEntity<PaymentDtos.PaymentResponse> verifyGatewayPayment(
            @Valid @RequestBody PaymentDtos.VerifyGatewayPaymentRequest req) {
        return ResponseEntity.ok(paymentService.verifyGatewayPayment(req));
    }

    @PostMapping("/librarian/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Record a counter payment (verified CASH/UPI -> SUCCESS + receipt, or unconfirmed -> PENDING)")
    public ResponseEntity<PaymentDtos.PaymentResponse> recordPayment(
            @Valid @RequestBody PaymentDtos.RecordPaymentRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long staffId = getUserId(userDetails);
        return ResponseEntity.status(201).body(paymentService.recordPayment(req, staffId));
    }

    @PostMapping("/librarian/payments/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Confirm a PENDING counter payment after verification and generate official receipt")
    public ResponseEntity<PaymentDtos.PaymentResponse> confirmPendingPayment(
            @PathVariable Long id,
            @RequestBody(required = false) PaymentDtos.ConfirmPaymentRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(paymentService.confirmPendingPayment(id, req, getUserId(userDetails)));
    }

    @PostMapping("/librarian/payments/{id}/fail")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    @Operation(summary = "Mark a PENDING payment as FAILED without generating any receipt")
    public ResponseEntity<PaymentDtos.PaymentResponse> failPendingPayment(
            @PathVariable Long id,
            @Valid @RequestBody PaymentDtos.FailPaymentRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(paymentService.failPendingPayment(id, req.reason(), getUserId(userDetails)));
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
