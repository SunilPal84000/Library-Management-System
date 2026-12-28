package com.library.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class StudentReportDtos {

    public record CreateStudyLogRequest(
            @NotNull(message = "Study date is required")
            LocalDate studyDate,

            @NotBlank(message = "Subject name is required")
            @Size(max = 120, message = "Subject name must not exceed 120 characters")
            String subjectName,

            @NotNull(message = "Study hours is required")
            @DecimalMin(value = "0.25", message = "Minimum study duration is 0.25 hours")
            @DecimalMax(value = "24.00", message = "Maximum study duration per entry is 24 hours")
            BigDecimal studyHours,

            @Min(value = 0, message = "Assigned homework count cannot be negative")
            Integer homeworkAssigned,

            @Min(value = 0, message = "Completed homework count cannot be negative")
            Integer homeworkCompleted,

            @Size(max = 150, message = "Test name must not exceed 150 characters")
            String testName,

            @DecimalMin(value = "0.00", message = "Marks obtained cannot be negative")
            BigDecimal testMarksObtained,

            @DecimalMin(value = "0.01", message = "Maximum marks must be positive")
            BigDecimal testMaxMarks,

            @Size(max = 40)
            String performanceRating,

            @Size(max = 500)
            String remarks
    ) {}

    public record AdminAttendanceMarkRequest(
            @NotNull(message = "Attendance date is required")
            LocalDate attendanceDate,
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            @Size(max = 255)
            String remarks
    ) {}

    public record StudyLogResponse(
            Long id,
            Long studentId,
            String studentCode,
            String studentName,
            LocalDate studyDate,
            String subjectName,
            BigDecimal studyHours,
            int homeworkAssigned,
            int homeworkCompleted,
            String testName,
            BigDecimal testMarksObtained,
            BigDecimal testMaxMarks,
            String performanceRating,
            String remarks,
            LocalDateTime createdAt
    ) {}

    public record SubjectDailySummary(
            String subjectName,
            BigDecimal studyHours,
            int homeworkCompleted,
            int homeworkAssigned,
            String testSummary,
            String performanceRating
    ) {}

    public record DailyStudentReportResponse(
            Long studentId,
            String studentCode,
            String studentName,
            LocalDate date,
            String formattedDate,
            String attendanceStatus,
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            Long attendanceDurationMinutes,
            BigDecimal totalStudyHours,
            int subjectsStudied,
            int homeworkCompleted,
            int homeworkAssigned,
            String dailyPerformance,
            List<SubjectDailySummary> subjectBreakdown,
            List<StudyLogResponse> entries
    ) {}

    public record MonthlyAttendanceDay(
            LocalDate date,
            String dayOfWeek,
            boolean workingDay,
            String status,
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            Long durationMinutes,
            BigDecimal studyHours
    ) {}

    public record MonthlySubjectSummary(
            String subjectName,
            BigDecimal totalStudyHours,
            int sessionsCount,
            int homeworkCompleted,
            int homeworkAssigned,
            int testsTaken,
            BigDecimal averageTestPercentage
    ) {}

    public record MonthlyTestResult(
            Long logId,
            LocalDate testDate,
            String subjectName,
            String testName,
            BigDecimal marksObtained,
            BigDecimal maxMarks,
            BigDecimal percentage,
            String performanceRating
    ) {}

    public record MonthlyStudentReportResponse(
            Long studentId,
            String studentCode,
            String studentName,
            String department,
            String semester,
            int year,
            int month,
            String monthLabel,
            int presentDays,
            int absentDays,
            int workingDays,
            BigDecimal attendancePercentage,
            BigDecimal totalStudyHours,
            int totalSubjectsStudied,
            int totalHomeworkCompleted,
            int totalHomeworkAssigned,
            BigDecimal averageTestPercentage,
            String overallPerformance,
            String progressSummary,
            List<MonthlySubjectSummary> subjectSummaries,
            List<MonthlyTestResult> testResults,
            List<MonthlyAttendanceDay> dailyAttendanceHistory
    ) {}
}
