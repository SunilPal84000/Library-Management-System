package com.library.lms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class DashboardDtos {

    public record AdminDashboardResponse(
            long totalBookTitles,
            long totalBookCopies,
            long availableBooks,
            long issuedBooks,
            long overdueBooks,
            long totalStudents,
            long totalLibrarians,
            BigDecimal totalRevenue,
            BigDecimal pendingFines,
            List<PaymentDtos.PaymentResponse> recentTransactions,
            Map<String, Long> booksByCategory,
            Map<String, BigDecimal> revenueByPaymentType
    ) {}

    public record LibrarianDashboardResponse(
            long totalBookTitles,
            long availableBooks,
            long issuedBooks,
            long overdueBooks,
            long pendingRequests,
            long totalStudents,
            BigDecimal todayCollections,
            List<IssueReturnDtos.BookIssueResponse> recentIssues
    ) {}

    public record StudentDashboardResponse(
            long activeIssuesCount,
            long overdueBooksCount,
            long pendingRequestsCount,
            BigDecimal pendingFines,
            BigDecimal totalPaid,
            String membershipStatus,
            List<IssueReturnDtos.BookIssueResponse> myBooks,
            List<PaymentDtos.ReceiptResponse> myReceipts
    ) {}

    public record ActivityLogResponse(
            Long id,
            String userEmail,
            String action,
            String module,
            String ipAddress,
            String details,
            LocalDateTime timestamp
    ) {}
}
