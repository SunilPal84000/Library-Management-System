package com.library.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.config.LibraryProperties;
import com.library.config.PaymentGatewayProperties;
import com.library.dto.PaymentDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private FineRepository fineRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReceiptRepository receiptRepository;

    private PaymentGatewayProperties gatewayProperties;
    private PaymentGatewayClient gatewayClient;
    private PaymentService paymentService;

    private User studentUser;
    private Student student;
    private Fine fine;

    @BeforeEach
    void setUp() {
        gatewayProperties = new PaymentGatewayProperties();
        gatewayClient = new PaymentGatewayClient(gatewayProperties, new ObjectMapper());
        paymentService = new PaymentService(
                paymentRepository, receiptRepository, studentRepository,
                userRepository, fineRepository, gatewayClient
        );

        studentUser = new User();
        studentUser.setId(10L);
        studentUser.setFirstName("Alice");
        studentUser.setLastName("Sharma");
        studentUser.setEmail("alice@student.edu");

        student = new Student();
        student.setId(1L);
        student.setUser(studentUser);
        student.setStudentCode("STU20260001");

        fine = new Fine();
        fine.setId(50L);
        fine.setStudent(student);
        fine.setAmount(new BigDecimal("50.00"));
        fine.setStatus(FineStatus.PENDING);
    }

    @Test
    @DisplayName("Should prevent duplicate transaction reference")
    void testRecordPayment_DuplicateReference_ThrowsException() {
        PaymentDtos.RecordPaymentRequest request = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.FINE_PAYMENT, PaymentMethod.UPI, new BigDecimal("50.00"),
                "UPI-TXN-123456", "Fine payment", 50L
        );

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(paymentRepository.existsByTransactionReferenceIgnoreCase("UPI-TXN-123456")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(request, 2L));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Should settle fine and generate receipt when confirmed payment is recorded")
    void testRecordPayment_SettlesFineAndGeneratesReceipt() {
        PaymentDtos.RecordPaymentRequest request = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.FINE_PAYMENT, PaymentMethod.CASH, new BigDecimal("50.00"),
                "CASH-REF-001", "Counter payment", 50L
        );

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(paymentRepository.existsByTransactionReferenceIgnoreCase("CASH-REF-001")).thenReturn(false);
        when(fineRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(fine));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId(200L);
            return p;
        });
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(invocation -> {
            Receipt r = invocation.getArgument(0);
            r.setId(300L);
            return r;
        });

        PaymentDtos.PaymentResponse response = paymentService.recordPayment(request, 2L);

        assertNotNull(response);
        assertEquals(PaymentStatus.SUCCESS, response.status());
        assertNotNull(response.receiptNumber());
        assertEquals(FineStatus.PAID, fine.getStatus());
        verify(fineRepository, times(1)).save(fine);
        verify(receiptRepository, times(1)).save(any(Receipt.class));
    }

    @Test
    @DisplayName("Should keep payment PENDING with no receipt when unconfirmed, then finalize on confirm")
    void testPendingPayment_ConfirmFlow() {
        PaymentDtos.RecordPaymentRequest pendingReq = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.FINE_PAYMENT, PaymentMethod.UPI, new BigDecimal("50.00"),
                null, "Awaiting UPI UTR confirmation", 50L, false
        );

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(fineRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(fine));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId(201L);
            return p;
        });

        PaymentDtos.PaymentResponse pendingRes = paymentService.recordPayment(pendingReq, 2L);
        assertEquals(PaymentStatus.PENDING, pendingRes.status());
        assertNull(pendingRes.receiptId());
        assertEquals(FineStatus.PENDING, fine.getStatus());
        verify(receiptRepository, never()).save(any(Receipt.class));

        // Now confirm the pending payment with a verified UTR
        Payment pendingEntity = new Payment();
        pendingEntity.setId(201L);
        pendingEntity.setPaymentUuid("PAY-PENDING201");
        pendingEntity.setStudent(student);
        pendingEntity.setAmount(new BigDecimal("50.00"));
        pendingEntity.setPaymentType(PaymentType.FINE_PAYMENT);
        pendingEntity.setPaymentMethod(PaymentMethod.UPI);
        pendingEntity.setStatus(PaymentStatus.PENDING);
        pendingEntity.setRemarks("[FINE:50]");

        when(paymentRepository.findByIdForUpdate(201L)).thenReturn(Optional.of(pendingEntity));
        when(paymentRepository.existsByTransactionReferenceIgnoreCase("UPI-VERIFIED-999")).thenReturn(false);
        when(receiptRepository.findByPaymentId(201L)).thenReturn(Optional.empty());
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(invocation -> {
            Receipt r = invocation.getArgument(0);
            r.setId(301L);
            return r;
        });

        PaymentDtos.PaymentResponse confirmedRes = paymentService.confirmPendingPayment(
                201L, new PaymentDtos.ConfirmPaymentRequest("UPI-VERIFIED-999", "Bank SMS verified", null), 2L);
        assertEquals(PaymentStatus.SUCCESS, confirmedRes.status());
        assertNotNull(confirmedRes.receiptNumber());
        assertEquals(FineStatus.PAID, fine.getStatus());
    }

    @Test
    @DisplayName("Should mark pending payment FAILED without receipt or settling fine")
    void testPendingPayment_FailFlow() {
        Payment pendingEntity = new Payment();
        pendingEntity.setId(202L);
        pendingEntity.setPaymentUuid("PAY-PENDING202");
        pendingEntity.setStudent(student);
        pendingEntity.setAmount(new BigDecimal("50.00"));
        pendingEntity.setPaymentType(PaymentType.FINE_PAYMENT);
        pendingEntity.setPaymentMethod(PaymentMethod.CASH);
        pendingEntity.setStatus(PaymentStatus.PENDING);

        when(paymentRepository.findByIdForUpdate(202L)).thenReturn(Optional.of(pendingEntity));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentDtos.PaymentResponse failedRes = paymentService.failPendingPayment(202L, "Instrument bounced", 2L);
        assertEquals(PaymentStatus.FAILED, failedRes.status());
        assertNull(failedRes.receiptId());
        assertEquals(FineStatus.PENDING, fine.getStatus());
        verify(receiptRepository, never()).save(any(Receipt.class));
    }

    @Test
    @DisplayName("Should reject online gateway payments unless real credentials are configured and signature verified")
    void testGatewayUnconfiguredAndSignatureVerification() {
        gatewayProperties.setKeyId("");
        gatewayProperties.setKeySecret("");

        PaymentDtos.CreateGatewayOrderRequest orderReq = new PaymentDtos.CreateGatewayOrderRequest(
                1L, PaymentType.MEMBERSHIP_FEE, new BigDecimal("500.00"), null, "Annual fee"
        );
        assertThrows(BadRequestException.class, () -> paymentService.createGatewayOrder(orderReq, 10L));

        // Direct GATEWAY_ONLINE via counter endpoint must also be blocked
        PaymentDtos.RecordPaymentRequest directGatewayReq = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.MEMBERSHIP_FEE, PaymentMethod.GATEWAY_ONLINE, new BigDecimal("500.00"),
                "FAKE-GW-1", "Bypass attempt", null
        );
        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(directGatewayReq, 2L));
    }

    @Test
    @DisplayName("Should mark gateway payment FAILED on bad signature and prevent duplicate verification on valid payment")
    void testGatewayVerify_InvalidSignatureThenDuplicatePrevention() {
        gatewayProperties.setKeyId("rzp_test_realkey");
        gatewayProperties.setKeySecret("super_secret_hmac_key");

        Payment gwPayment = new Payment();
        gwPayment.setId(205L);
        gwPayment.setPaymentUuid("PAY-GW205");
        gwPayment.setStudent(student);
        gwPayment.setAmount(new BigDecimal("500.00"));
        gwPayment.setPaymentType(PaymentType.MEMBERSHIP_FEE);
        gwPayment.setPaymentMethod(PaymentMethod.GATEWAY_ONLINE);
        gwPayment.setStatus(PaymentStatus.PENDING);
        gwPayment.setGatewayOrderId("order_real_123");

        when(paymentRepository.findByPaymentUuidForUpdate("PAY-GW205")).thenReturn(Optional.of(gwPayment));
        when(paymentRepository.existsByGatewayPaymentId("pay_real_456")).thenReturn(false);
        when(paymentRepository.existsByTransactionReferenceIgnoreCase("pay_real_456")).thenReturn(false);

        assertThrows(BadRequestException.class, () -> paymentService.verifyGatewayPayment(
                new PaymentDtos.VerifyGatewayPaymentRequest("PAY-GW205", "order_real_123", "pay_real_456", "bad_sig")));
        assertEquals(PaymentStatus.FAILED, gwPayment.getStatus());
        verify(receiptRepository, never()).save(any(Receipt.class));

        // Re-verify an already finalized payment must reject duplicates
        gwPayment.setStatus(PaymentStatus.SUCCESS);
        assertThrows(BadRequestException.class, () -> paymentService.verifyGatewayPayment(
                new PaymentDtos.VerifyGatewayPaymentRequest("PAY-GW205", "order_real_123", "pay_real_456", "valid_sig")));
    }

    @Test
    @DisplayName("Should generate valid PDF bytes only for SUCCESS payments and compute valid HMAC signatures when configured")
    void testPdfReceiptAndGatewayHmacVerification() throws Exception {
        PaymentGatewayProperties props = new PaymentGatewayProperties();
        props.setKeyId("rzp_test_realkey");
        props.setKeySecret("super_secret_hmac_key");
        PaymentGatewayClient realClient = new PaymentGatewayClient(props, new ObjectMapper());

        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec("super_secret_hmac_key".getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
        String expectedSig = java.util.HexFormat.of().formatHex(mac.doFinal("order_1|pay_2".getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        assertTrue(realClient.isConfigured());
        assertTrue(realClient.verifyPaymentSignature("order_1", "pay_2", expectedSig));
        assertFalse(realClient.verifyPaymentSignature("order_1", "pay_2", "tampered_sig"));

        Payment p = new Payment();
        p.setPaymentUuid("PAY-PDF1");
        p.setStudent(student);
        p.setAmount(new BigDecimal("150.00"));
        p.setPaymentType(PaymentType.MEMBERSHIP_FEE);
        p.setPaymentMethod(PaymentMethod.CASH);
        p.setStatus(PaymentStatus.PENDING);

        Receipt r = new Receipt();
        r.setReceiptNumber("RCP-TEST0001");
        r.setPayment(p);
        r.setIssuedDate(java.time.LocalDateTime.now());

        PdfReceiptService pdfService = new PdfReceiptService(new LibraryProperties());
        assertThrows(BadRequestException.class, () -> pdfService.generateReceiptPdf(r));

        p.setStatus(PaymentStatus.SUCCESS);
        p.setPaymentDate(java.time.LocalDateTime.now());
        byte[] pdf = pdfService.generateReceiptPdf(r);
        assertTrue(pdf.length > 500);
        assertEquals("%PDF", new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
    }

    @Test
    @DisplayName("Should require configured LIBRARY_UPI_ID and keep student QR UPI submissions PENDING until verified")
    void testStudentUpiQrSubmissionLifecycle() {
        LibrarySettingRepository settingRepo = mock(LibrarySettingRepository.class);
        paymentService.setSettingRepository(settingRepo);
        paymentService.setLibraryProperties(new LibraryProperties());

        when(settingRepo.findByKey("LIBRARY_UPI_ID")).thenReturn(Optional.empty());
        PaymentDtos.StudentUpiSubmitRequest req = new PaymentDtos.StudentUpiSubmitRequest(
                PaymentType.FINE_PAYMENT, new BigDecimal("50.00"), "UTR123456789", 50L, "QR scan"
        );
        assertThrows(BadRequestException.class, () -> paymentService.submitStudentUpiPayment(1L, req));

        when(settingRepo.findByKey("LIBRARY_UPI_ID"))
                .thenReturn(Optional.of(new LibrarySetting("LIBRARY_UPI_ID", "apexlibrary@okaxis", "UPI")));
        when(settingRepo.findByKey("LIBRARY_NAME")).thenReturn(Optional.empty());
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(paymentRepository.existsByTransactionReferenceIgnoreCase("UTR123456789")).thenReturn(false);
        when(fineRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(fine));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(777L);
            return p;
        });

        PaymentDtos.PaymentResponse submitted = paymentService.submitStudentUpiPayment(1L, req);
        assertEquals(PaymentStatus.PENDING, submitted.status());
        assertNull(submitted.receiptId());
        assertEquals(FineStatus.PENDING, fine.getStatus());
        verify(receiptRepository, never()).save(any(Receipt.class));
    }
}
