package com.library.service;

import com.library.dto.AttendanceDtos;
import com.library.entity.AttendanceStatus;
import com.library.entity.MembershipStatus;
import com.library.entity.Student;
import com.library.entity.StudentAttendance;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.StudentAttendanceRepository;
import com.library.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    private final StudentAttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;

    public AttendanceService(StudentAttendanceRepository attendanceRepository, StudentRepository studentRepository) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
    }

    @Transactional
    public AttendanceDtos.AttendanceResponse checkIn(Long studentUserId, String remarks) {
        Student student = studentRepository.findByUserId(studentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + studentUserId));

        if (!student.getUser().isActive()) {
            throw new BadRequestException("Your student account is inactive.");
        }
        if (student.getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new BadRequestException("Active membership is required to mark library attendance.");
        }

        var openSession = attendanceRepository.findFirstOpenSessionByStudentId(student.getId());
        if (openSession.isPresent()) {
            throw new BadRequestException("You are already checked in since " + openSession.get().getCheckInTime() + ". Please check out first.");
        }

        StudentAttendance record = new StudentAttendance();
        record.setStudent(student);
        record.setAttendanceDate(LocalDate.now());
        record.setCheckInTime(LocalDateTime.now());
        record.setStatus(AttendanceStatus.PRESENT);
        record.setRemarks(remarks != null && !remarks.isBlank() ? remarks.trim() : null);

        return toResponse(attendanceRepository.save(record));
    }

    @Transactional
    public AttendanceDtos.AttendanceResponse checkOut(Long studentUserId, String remarks) {
        Student student = studentRepository.findByUserId(studentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + studentUserId));

        StudentAttendance openSession = attendanceRepository.findFirstOpenSessionByStudentId(student.getId())
                .orElseThrow(() -> new BadRequestException("No active check-in session found. Please mark Check-In first."));

        LocalDateTime now = LocalDateTime.now();
        openSession.setCheckOutTime(now);
        openSession.setStatus(AttendanceStatus.COMPLETED);
        if (remarks != null && !remarks.isBlank()) {
            String prefix = openSession.getRemarks() != null ? openSession.getRemarks() + " | " : "";
            openSession.setRemarks(prefix + remarks.trim());
        }

        return toResponse(attendanceRepository.save(openSession));
    }

    public List<AttendanceDtos.AttendanceResponse> getStudentAttendance(Long studentUserId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        Student student = studentRepository.findByUserId(studentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + studentUserId));
        return attendanceRepository.findByStudentIdAndDateRange(student.getId(), fromDate, toDate)
                .stream().map(this::toResponse).toList();
    }

    public List<AttendanceDtos.AttendanceResponse> getAllAttendance(LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return attendanceRepository.findAllByDateRange(fromDate, toDate)
                .stream().map(this::toResponse).toList();
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("Starting date cannot be after ending date.");
        }
    }

    public AttendanceDtos.AttendanceResponse toResponse(StudentAttendance a) {
        Long durationMinutes = a.getCheckOutTime() != null
                ? Duration.between(a.getCheckInTime(), a.getCheckOutTime()).toMinutes()
                : null;
        return new AttendanceDtos.AttendanceResponse(
                a.getId(),
                a.getStudent().getId(),
                a.getStudent().getStudentCode(),
                a.getStudent().getUser().getFullName(),
                a.getAttendanceDate(),
                a.getCheckInTime(),
                a.getCheckOutTime(),
                durationMinutes,
                a.getStatus(),
                a.getRemarks()
        );
    }
}
