package com.library.service;

import com.library.dto.PaymentDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ReceiptRepository receiptRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final FineRepository fineRepository;

    public PaymentService(PaymentRepository paymentRepository, ReceiptRepository receiptRepository,
                          StudentRepository studentRepository, UserRepository userRepository,
                          FineRepository fineRepository) {
        this.paymentRepository = paymentRepository;
        this.receiptRepository = receiptRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.fineRepository = fineRepository;
    }

    @Transactional
    public PaymentDtos.PaymentResponse recordPayment(PaymentDtos.RecordPaymentRequest req, Long recordedByUserId) {
        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + req.studentId()));

        User recordedBy = null;
        if (recordedByUserId != null) {
            recordedBy = userRepository.findById(recordedByUserId).orElse(null);
        }

        // Check for duplicate reference
        if (req.transactionReference() != null && !req.transactionReference().isBlank()) {
            if (paymentRepository.existsByTransactionReferenceIgnoreCase(req.transactionReference().trim())) {
                throw new BadRequestException("A payment with transaction reference '" + req.transactionReference() + "' has already been processed.");
            }
        }

        // Validate fine before creating payment if fineId provided
        Fine targetFine = null;
        if (req.fineId() != null) {
            targetFine = fineRepository.findById(req.fineId())
                    .orElseThrow(() -> new ResourceNotFoundException("Fine not found with id: " + req.fineId()));
            if (!targetFine.getStudent().getId().equals(student.getId())) {
                throw new BadRequestException("Fine does not belong to the specified student.");
            }
            if (targetFine.getStatus() != FineStatus.PENDING) {
                throw new BadRequestException("Fine #" + targetFine.getId() + " is already " + targetFine.getStatus() + ".");
            }
            if (req.amount().compareTo(targetFine.getRemainingAmount()) > 0) {
                throw new BadRequestException("Payment amount ₹" + req.amount() + " exceeds remaining fine balance ₹" + targetFine.getRemainingAmount() + ".");
            }
        }

        Payment payment = new Payment();
        payment.setPaymentUuid("PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        payment.setStudent(student);
        payment.setAmount(req.amount());
        payment.setPaymentType(req.paymentType());
        payment.setPaymentMethod(req.paymentMethod());
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionReference(req.transactionReference() != null ? req.transactionReference().trim() : null);
        payment.setRecordedBy(recordedBy);
        payment.setRemarks(req.remarks());
        payment.setPaymentDate(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        // Generate paid receipt immediately
        Receipt receipt = new Receipt();
        receipt.setReceiptNumber("RCP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        receipt.setPayment(payment);
        receipt.setIssuedDate(LocalDateTime.now());
        receipt = receiptRepository.save(receipt);

        // Settle fine if applicable
        if (targetFine != null) {
            targetFine.setPaidAmount(targetFine.getPaidAmount().add(payment.getAmount()));
            if (targetFine.getPaidAmount().compareTo(targetFine.getAmount()) >= 0) {
                targetFine.setStatus(FineStatus.PAID);
            }
            fineRepository.save(targetFine);
        }

        return toPaymentResponse(payment, receipt.getId(), receipt.getReceiptNumber());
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
