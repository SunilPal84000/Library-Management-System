package com.library.dto;

import com.library.entity.PaymentMethod;
import com.library.entity.PaymentStatus;
import com.library.entity.PaymentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
            Long fineId,
            Boolean confirmed
    ) {
        public RecordPaymentRequest(Long studentId, PaymentType paymentType, PaymentMethod paymentMethod,
                                    BigDecimal amount, String transactionReference, String remarks, Long fineId) {
            this(studentId, paymentType, paymentMethod, amount, transactionReference, remarks, fineId, Boolean.TRUE);
        }
    }

    public record ConfirmPaymentRequest(
            String transactionReference,
            String remarks,
            Long fineId
    ) {}

    public record FailPaymentRequest(
            @NotBlank(message = "Failure reason is required")
            String reason
    ) {}

    public record GatewayStatusResponse(
            boolean configured,
            String provider,
            String publicKeyId,
            String currency
    ) {}

    public record CreateGatewayOrderRequest(
            @NotNull(message = "Student ID is required")
            Long studentId,

            @NotNull(message = "Payment type is required")
            PaymentType paymentType,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Amount must be at least 1.00")
            BigDecimal amount,

            Long fineId,
            String remarks
    ) {}

    public record GatewayOrderResponse(
            Long paymentId,
            String paymentUuid,
            String gatewayOrderId,
            String provider,
            String publicKeyId,
            BigDecimal amount,
            String currency,
            PaymentStatus status
    ) {}

    public record VerifyGatewayPaymentRequest(
            @NotBlank(message = "Payment UUID is required")
            String paymentUuid,

            @NotBlank(message = "Gateway Order ID is required")
            String gatewayOrderId,

            @NotBlank(message = "Gateway Payment ID is required")
            String gatewayPaymentId,

            @NotBlank(message = "Gateway signature is required")
            String gatewaySignature
    ) {}

    public record UpiQrConfigResponse(
            boolean configured,
            String upiId,
            String payeeName
    ) {}

    public record StudentUpiSubmitRequest(
            @NotNull(message = "Payment type is required")
            PaymentType paymentType,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Amount must be at least 1.00")
            BigDecimal amount,

            @NotBlank(message = "UPI Transaction / UTR reference is required")
            String transactionReference,

            Long fineId,
            String remarks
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
