package com.library.dto;

import com.library.entity.PaymentMethod;
import com.library.entity.PaymentStatus;
import com.library.entity.PaymentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentDtos {

    public record RecordPaymentRequest(
            @NotNull(message = "Student ID is required")
            Long studentId,

            @NotNull(message = "Payment type is required")
            PaymentType paymentType,

            @NotNull(message = "Payment method is required")
            PaymentMethod paymentMethod,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Amount must be at least 1.00")
            BigDecimal amount,

            String transactionReference,
            String remarks,
            Long fineId
    ) {}

    public record PaymentResponse(
            Long id,
            String paymentUuid,
            Long studentId,
            String studentCode,
            String studentName,
            String studentEmail,
            PaymentType paymentType,
            PaymentMethod paymentMethod,
            BigDecimal amount,
            PaymentStatus status,
            String transactionReference,
            String remarks,
            Long receiptId,
            String receiptNumber,
            LocalDateTime paymentDate,
            LocalDateTime createdAt
    ) {}

    public record ReceiptResponse(
            Long id,
            String receiptNumber,
            String paymentUuid,
            String studentCode,
            String studentName,
            String studentEmail,
            PaymentType paymentType,
            PaymentMethod paymentMethod,
            BigDecimal amount,
            LocalDateTime paymentDate,
            LocalDateTime issuedDate
    ) {}
}
