package com.library.dto;

import com.library.entity.AttendanceStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class AttendanceDtos {

    public record AttendanceMarkRequest(
            String remarks
    ) {}

    public record AttendanceResponse(
            Long id,
            Long studentId,
            String studentCode,
            String studentName,
            LocalDate attendanceDate,
            LocalDateTime checkInTime,
            LocalDateTime checkOutTime,
            Long durationMinutes,
            AttendanceStatus status,
            String remarks
    ) {}
}
