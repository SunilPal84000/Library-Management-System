package com.library.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class ReportDtos {

    public record DailyCollectionReport(
            LocalDate date,
            BigDecimal totalAmount,
            long transactionCount,
            Map<String, BigDecimal> byPaymentMethod,
            Map<String, BigDecimal> byPaymentType,
            List<PaymentDtos.PaymentResponse> transactions
    ) {}

    public record MonthlyCollectionReport(
            int year,
            int month,
            BigDecimal totalAmount,
            long transactionCount,
            Map<String, BigDecimal> byPaymentMethod,
            Map<String, BigDecimal> byPaymentType,
            Map<Integer, BigDecimal> dailyTotals
    ) {}

    public record StudentActivityReport(
            Long studentId,
            String studentCode,
            String fullName,
            String email,
            String department,
            String membershipStatus,
            long activeLoans,
            long totalLoans,
            long overdueLoans,
            BigDecimal pendingFines,
            BigDecimal totalPaid
    ) {}
}
