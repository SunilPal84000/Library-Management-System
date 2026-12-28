package com.library.dto;

import com.library.entity.BookCondition;
import com.library.entity.FineStatus;
import com.library.entity.FineType;
import com.library.entity.IssueStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class IssueReturnDtos {

    public record IssueBookRequest(
            @NotNull(message = "Book ID is required")
            Long bookId,

            @NotNull(message = "Student ID is required")
            Long studentId,

            LocalDate dueDate,
            String remarks
    ) {}

    public record StudentRequestBookDto(
            @NotNull(message = "Book ID is required")
            Long bookId,
            String remarks
    ) {}

    public record ReturnBookRequest(
            @NotNull(message = "Book Issue ID is required")
            Long issueId,

            @NotNull(message = "Condition status is required")
            BookCondition conditionStatus,

            @DecimalMin(value = "0.00", message = "Damage fine cannot be negative")
            BigDecimal damageFine,

            String remarks
    ) {}

    public record BookIssueResponse(
            Long id,
            Long bookId,
            String bookTitle,
            String bookIsbn,
            Long studentId,
            String studentCode,
            String studentName,
            LocalDate issueDate,
            LocalDate dueDate,
            LocalDate reissueDate,
            int reissueCount,
            IssueStatus status,
            long overdueDays,
            BigDecimal estimatedFine,
            String remarks,
            LocalDateTime createdAt
    ) {}

    public record BookReturnResponse(
            Long id,
            Long issueId,
            String bookTitle,
            String studentCode,
            String studentName,
            LocalDate returnDate,
            BookCondition conditionStatus,
            int lateDays,
            BigDecimal fineAmount,
            String remarks,
            LocalDateTime createdAt
    ) {}

    public record FineResponse(
            Long id,
            Long studentId,
            String studentCode,
            String studentName,
            Long bookIssueId,
            String bookTitle,
            FineType fineType,
            BigDecimal amount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            FineStatus status,
            String description,
            LocalDateTime createdAt
    ) {}

    public record FineCalculationResponse(
            Long issueId,
            String bookTitle,
            String studentCode,
            String studentName,
            LocalDate dueDate,
            long lateDays,
            BigDecimal ratePerDay,
            BigDecimal calculatedFine
    ) {}
}
