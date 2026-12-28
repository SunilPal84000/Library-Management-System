package com.library.service;

import com.library.config.LibraryProperties;
import com.library.dto.PaymentDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class PaymentService {

    private static final Pattern FINE_TAG_PATTERN = Pattern.compile("\\[FINE:(\\d+)]");

    private final PaymentRepository paymentRepository;
    private final ReceiptRepository receiptRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final FineRepository fineRepository;
    private final PaymentGatewayClient gatewayClient;
    private LibrarySettingRepository settingRepository;
    private LibraryProperties libraryProperties;

    public PaymentService(PaymentRepository paymentRepository, ReceiptRepository receiptRepository,
                          StudentRepository studentRepository, UserRepository userRepository,
                          FineRepository fineRepository, PaymentGatewayClient gatewayClient) {
        this.paymentRepository = paymentRepository;
        this.receiptRepository = receiptRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.fineRepository = fineRepository;
        this.gatewayClient = gatewayClient;
    }

    @Autowired(required = false)
    public void setSettingRepository(LibrarySettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    @Autowired(required = false)
    public void setLibraryProperties(LibraryProperties libraryProperties) {
        this.libraryProperties = libraryProperties;
    }

    public PaymentDtos.UpiQrConfigResponse getUpiQrConfig() {
        String upiId = "";
        String payeeName = libraryProperties != null ? libraryProperties.getName() : "Apex Central Academic Library";
        if (settingRepository != null) {
            upiId = settingRepository.findByKey("LIBRARY_UPI_ID")
                    .map(s -> s.getValue() != null ? s.getValue().trim() : "")
                    .orElse("");
            payeeName = settingRepository.findByKey("LIBRARY_NAME")
                    .map(s -> s.getValue() != null && !s.getValue().isBlank() ? s.getValue().trim() : null)
                    .orElse(payeeName);
        }
        boolean configured = !upiId.isBlank() && upiId.contains("@");
        return new PaymentDtos.UpiQrConfigResponse(configured, configured ? upiId : null, payeeName);
    }

    @Transactional
    public PaymentDtos.PaymentResponse submitStudentUpiPayment(Long studentId, PaymentDtos.StudentUpiSubmitRequest req) {
        PaymentDtos.UpiQrConfigResponse qrConfig = getUpiQrConfig();
        if (!qrConfig.configured()) {
            throw new BadRequestException(
                    "UPI QR payments are not configured yet. Please contact the Administrator to configure LIBRARY_UPI_ID in System Settings, or pay at the counter.");
        }

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + studentId));

        String cleanRef = cleanReference(req.transactionReference());
        if (cleanRef == null || cleanRef.length() < 6) {
            throw new BadRequestException("Please enter a valid UPI Transaction / UTR reference (minimum 6 characters).");
        }
        checkDuplicateReference(cleanRef);

        Fine targetFine = req.fineId() != null
                ? validateAndLockFine(req.fineId(), student, req.amount())
                : null;

        // Record strictly as PENDING until Admin/Librarian confirms real receipt of funds
        Payment payment = new Payment();
        payment.setPaymentUuid(generatePaymentUuid());
        payment.setStudent(student);
        payment.setAmount(req.amount());
        payment.setPaymentType(req.paymentType());
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionReference(cleanRef);
        String note = req.remarks() != null && !req.remarks().isBlank()
                ? req.remarks().trim()
                : "Student UPI QR submission (awaiting staff verification)";
        payment.setRemarks(appendFineTag(note, targetFine != null ? targetFine.getId() : null));
        payment = paymentRepository.save(payment);

        return toPaymentResponse(payment, null, null);
    }

    public PaymentDtos.GatewayStatusResponse getGatewayStatus() {
        return new PaymentDtos.GatewayStatusResponse(
                gatewayClient.isConfigured(),
                gatewayClient.getProvider(),
                gatewayClient.getPublicKeyId(),
                gatewayClient.getCurrency()
        );
    }

    @Transactional
    public PaymentDtos.PaymentResponse recordPayment(PaymentDtos.RecordPaymentRequest req, Long recordedByUserId) {
        if (req.paymentMethod() == PaymentMethod.GATEWAY_ONLINE) {
            throw new BadRequestException(
                    "Online gateway payments cannot be marked paid directly. Initiate a gateway order and complete cryptographic signature verification.");
        }

        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + req.studentId()));

        User recordedBy = recordedByUserId != null
                ? userRepository.findById(recordedByUserId).orElse(null)
                : null;

        boolean confirmNow = !Boolean.FALSE.equals(req.confirmed());
        String cleanRef = cleanReference(req.transactionReference());

        if (confirmNow && req.paymentMethod() == PaymentMethod.UPI && cleanRef == null) {
            throw new BadRequestException("A verified UPI transaction reference / UTR is required to confirm a UPI payment.");
        }

        checkDuplicateReference(cleanRef);

        Fine targetFine = req.fineId() != null
                ? validateAndLockFine(req.fineId(), student, req.amount())
                : null;

        Payment payment = new Payment();
        payment.setPaymentUuid(generatePaymentUuid());
        payment.setStudent(student);
        payment.setAmount(req.amount());
        payment.setPaymentType(req.paymentType());
        payment.setPaymentMethod(req.paymentMethod());
        payment.setTransactionReference(cleanRef);
        payment.setRecordedBy(recordedBy);

        if (!confirmNow) {
            payment.setStatus(PaymentStatus.PENDING);
            payment.setRemarks(appendFineTag(req.remarks(), targetFine != null ? targetFine.getId() : null));
            payment = paymentRepository.save(payment);
            return toPaymentResponse(payment, null, null);
        }

        payment.setRemarks(req.remarks());
        Receipt receipt = finalizeVerifiedPayment(payment, targetFine);
        return toPaymentResponse(payment, receipt.getId(), receipt.getReceiptNumber());
    }

    @Transactional
    public PaymentDtos.PaymentResponse confirmPendingPayment(Long paymentId, PaymentDtos.ConfirmPaymentRequest req, Long staffUserId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + paymentId));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("Only PENDING payments can be confirmed (current status: " + payment.getStatus() + ").");
        }
        if (payment.getPaymentMethod() == PaymentMethod.GATEWAY_ONLINE) {
            throw new BadRequestException("Online gateway payments must be confirmed via gateway signature verification.");
        }

        String ref = req != null ? cleanReference(req.transactionReference()) : null;
        if (ref == null) {
            ref = payment.getTransactionReference();
        } else if (!ref.equalsIgnoreCase(payment.getTransactionReference())) {
            checkDuplicateReference(ref);
            payment.setTransactionReference(ref);
        }

        if (payment.getPaymentMethod() == PaymentMethod.UPI && (ref == null || ref.isBlank())) {
            throw new BadRequestException("Transaction reference / UTR is required to confirm a UPI payment.");
        }

        Long fineId = (req != null && req.fineId() != null) ? req.fineId() : extractFineTag(payment.getRemarks());
        if (staffUserId != null && payment.getRecordedBy() == null) {
            payment.setRecordedBy(userRepository.findById(staffUserId).orElse(null));
        }
        if (req != null && req.remarks() != null && !req.remarks().isBlank()) {
            payment.setRemarks(req.remarks().trim());
        }

        Fine targetFine = fineId != null
                ? validateAndLockFine(fineId, payment.getStudent(), payment.getAmount())
                : null;

        Receipt receipt = finalizeVerifiedPayment(payment, targetFine);
        return toPaymentResponse(payment, receipt.getId(), receipt.getReceiptNumber());
    }

    @Transactional
    public PaymentDtos.PaymentResponse failPendingPayment(Long paymentId, String reason, Long staffUserId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + paymentId));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("Only PENDING payments can be marked FAILED (current status: " + payment.getStatus() + ").");
        }
        if (staffUserId != null && payment.getRecordedBy() == null) {
            payment.setRecordedBy(userRepository.findById(staffUserId).orElse(null));
        }

        payment.setStatus(PaymentStatus.FAILED);
        String prefix = payment.getRemarks() != null && !payment.getRemarks().isBlank() ? payment.getRemarks() + " | " : "";
        payment.setRemarks(prefix + "Failed: " + reason.trim());
        payment = paymentRepository.save(payment);
        return toPaymentResponse(payment, null, null);
    }

    @Transactional
    public PaymentDtos.GatewayOrderResponse createGatewayOrder(PaymentDtos.CreateGatewayOrderRequest req, Long actorUserId) {
        if (!gatewayClient.isConfigured()) {
            throw new BadRequestException(
                    "Online payment gateway is not configured. Please configure GATEWAY_KEY_ID and GATEWAY_KEY_SECRET or pay at the counter.");
        }

        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + req.studentId()));

        Fine targetFine = req.fineId() != null
                ? validateAndLockFine(req.fineId(), student, req.amount())
                : null;

        String paymentUuid = generatePaymentUuid();
        String gatewayOrderId = gatewayClient.createOrder(req.amount(), paymentUuid);

        Payment payment = new Payment();
        payment.setPaymentUuid(paymentUuid);
        payment.setStudent(student);
        payment.setAmount(req.amount());
        payment.setPaymentType(req.paymentType());
        payment.setPaymentMethod(PaymentMethod.GATEWAY_ONLINE);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setGatewayOrderId(gatewayOrderId);
        payment.setRecordedBy(actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null);
        payment.setRemarks(appendFineTag(req.remarks(), targetFine != null ? targetFine.getId() : null));
        payment = paymentRepository.save(payment);

        return new PaymentDtos.GatewayOrderResponse(
                payment.getId(),
                payment.getPaymentUuid(),
                payment.getGatewayOrderId(),
                gatewayClient.getProvider(),
                gatewayClient.getPublicKeyId(),
                payment.getAmount(),
                gatewayClient.getCurrency(),
                payment.getStatus()
        );
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public PaymentDtos.PaymentResponse verifyGatewayPayment(PaymentDtos.VerifyGatewayPaymentRequest req) {
        Payment payment = paymentRepository.findByPaymentUuidForUpdate(req.paymentUuid().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found: " + req.paymentUuid()));

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            throw new BadRequestException("Duplicate payment verification blocked: payment is already confirmed.");
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("Cannot verify payment in status: " + payment.getStatus());
        }
        if (payment.getGatewayOrderId() == null || !payment.getGatewayOrderId().equals(req.gatewayOrderId().trim())) {
            throw new BadRequestException("Gateway order ID does not match initiated payment order.");
        }
        if (paymentRepository.existsByGatewayPaymentId(req.gatewayPaymentId().trim())) {
            throw new BadRequestException("Duplicate gateway payment ID detected.");
        }
        checkDuplicateReference(req.gatewayPaymentId().trim());

        boolean signatureValid = gatewayClient.verifyPaymentSignature(
                req.gatewayOrderId(), req.gatewayPaymentId(), req.gatewaySignature());
        if (!signatureValid) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setGatewayPaymentId(req.gatewayPaymentId().trim());
            String prefix = payment.getRemarks() != null && !payment.getRemarks().isBlank() ? payment.getRemarks() + " | " : "";
            payment.setRemarks(prefix + "Gateway signature verification failed");
            paymentRepository.save(payment);
            throw new BadRequestException("Gateway payment verification failed. Transaction marked as FAILED.");
        }

        payment.setGatewayPaymentId(req.gatewayPaymentId().trim());
        payment.setTransactionReference(req.gatewayPaymentId().trim());

        Long fineId = extractFineTag(payment.getRemarks());
        Fine targetFine = fineId != null
                ? validateAndLockFine(fineId, payment.getStudent(), payment.getAmount())
                : null;

        Receipt receipt = finalizeVerifiedPayment(payment, targetFine);
        return toPaymentResponse(payment, receipt.getId(), receipt.getReceiptNumber());
    }

    private Receipt finalizeVerifiedPayment(Payment payment, Fine targetFine) {
        if (receiptRepository.findByPaymentId(payment.getId()).isPresent()) {
            throw new BadRequestException("Receipt has already been issued for this payment.");
        }

        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaymentDate(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        Receipt receipt = new Receipt();
        receipt.setReceiptNumber("RCP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        receipt.setPayment(payment);
        receipt.setIssuedDate(LocalDateTime.now());
        receipt = receiptRepository.save(receipt);

        if (targetFine != null) {
            targetFine.setPaidAmount(targetFine.getPaidAmount().add(payment.getAmount()));
            if (targetFine.getPaidAmount().compareTo(targetFine.getAmount()) >= 0) {
                targetFine.setStatus(FineStatus.PAID);
            }
            fineRepository.save(targetFine);
        }

        if (payment.getPaymentType() == PaymentType.MEMBERSHIP_FEE
                && payment.getStudent().getMembershipStatus() == MembershipStatus.EXPIRED) {
            Student student = payment.getStudent();
            student.setMembershipStatus(MembershipStatus.ACTIVE);
            studentRepository.save(student);
        }

        return receipt;
    }

    private Fine validateAndLockFine(Long fineId, Student student, BigDecimal amount) {
        Fine fine = fineRepository.findByIdForUpdate(fineId)
                .orElseThrow(() -> new ResourceNotFoundException("Fine not found with id: " + fineId));
        if (!fine.getStudent().getId().equals(student.getId())) {
            throw new BadRequestException("Fine does not belong to the specified student.");
        }
        if (fine.getStatus() != FineStatus.PENDING) {
            throw new BadRequestException("Fine #" + fine.getId() + " is already " + fine.getStatus() + ".");
        }
        if (amount.compareTo(fine.getRemainingAmount()) > 0) {
            throw new BadRequestException("Payment amount INR " + amount + " exceeds remaining fine balance INR " + fine.getRemainingAmount() + ".");
        }
        return fine;
    }

    private void checkDuplicateReference(String cleanRef) {
        if (cleanRef != null && paymentRepository.existsByTransactionReferenceIgnoreCase(cleanRef)) {
            throw new BadRequestException("A payment with transaction reference '" + cleanRef + "' has already been processed.");
        }
    }

    private String cleanReference(String ref) {
        if (ref == null) return null;
        String trimmed = ref.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String generatePaymentUuid() {
        return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    private String appendFineTag(String remarks, Long fineId) {
        String base = remarks != null ? remarks.trim() : "";
        if (fineId == null) return base.isEmpty() ? null : base;
        String tag = "[FINE:" + fineId + "]";
        if (base.contains(tag)) return base;
        return base.isEmpty() ? tag : base + " " + tag;
    }

    private Long extractFineTag(String remarks) {
        if (remarks == null) return null;
        Matcher m = FINE_TAG_PATTERN.matcher(remarks);
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public List<PaymentDtos.PaymentResponse> getAllPayments() {
        return paymentRepository.findAllWithDetails().stream().map(p -> {
            Receipt receipt = receiptRepository.findByPaymentId(p.getId()).orElse(null);
            return toPaymentResponse(p, receipt != null ? receipt.getId() : null, receipt != null ? receipt.getReceiptNumber() : null);
        }).toList();
    }

    public List<PaymentDtos.PaymentResponse> getPaymentsForStudent(Long studentId) {
        return paymentRepository.findByStudentIdWithDetails(studentId).stream().map(p -> {
            Receipt receipt = receiptRepository.findByPaymentId(p.getId()).orElse(null);
            return toPaymentResponse(p, receipt != null ? receipt.getId() : null, receipt != null ? receipt.getReceiptNumber() : null);
        }).toList();
    }

    public List<PaymentDtos.ReceiptResponse> getAllReceipts() {
        return receiptRepository.findAllWithDetails().stream().map(this::toReceiptResponse).toList();
    }

    public List<PaymentDtos.ReceiptResponse> getReceiptsForStudent(Long studentId) {
        return receiptRepository.findByStudentIdWithDetails(studentId).stream().map(this::toReceiptResponse).toList();
    }

    public Receipt getReceiptEntity(Long id) {
        return receiptRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found with id: " + id));
    }

    public PaymentDtos.ReceiptResponse verifyReceiptByNumber(String receiptNumber) {
        Receipt receipt = receiptRepository.findByReceiptNumberWithDetails(receiptNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found: " + receiptNumber));
        if (receipt.getPayment().getStatus() != PaymentStatus.SUCCESS) {
            throw new BadRequestException("Payment associated with receipt '" + receiptNumber + "' is not verified as PAID.");
        }
        return toReceiptResponse(receipt);
    }

    public PaymentDtos.PaymentResponse toPaymentResponse(Payment p, Long receiptId, String receiptNumber) {
        return new PaymentDtos.PaymentResponse(
                p.getId(), p.getPaymentUuid(), p.getStudent().getId(), p.getStudent().getStudentCode(),
                p.getStudent().getUser().getFullName(), p.getStudent().getUser().getEmail(),
                p.getPaymentType(), p.getPaymentMethod(), p.getAmount(), p.getStatus(),
                p.getTransactionReference(), p.getRemarks(), receiptId, receiptNumber,
                p.getPaymentDate(), p.getCreatedAt()
        );
    }

    public PaymentDtos.ReceiptResponse toReceiptResponse(Receipt r) {
        Payment p = r.getPayment();
        return new PaymentDtos.ReceiptResponse(
                r.getId(), r.getReceiptNumber(), p.getPaymentUuid(),
                p.getStudent().getStudentCode(), p.getStudent().getUser().getFullName(), p.getStudent().getUser().getEmail(),
                p.getPaymentType(), p.getPaymentMethod(), p.getAmount(), p.getPaymentDate(), r.getIssuedDate()
        );
    }
}
