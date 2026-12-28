package com.library.service;

import com.library.dto.AttendanceDtos;
import com.library.entity.AttendanceStatus;
import com.library.entity.MembershipStatus;
import com.library.entity.Student;
import com.library.entity.StudentAttendance;
import com.library.entity.User;
import com.library.exception.BadRequestException;
import com.library.repository.StudentAttendanceRepository;
import com.library.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    @Mock
    private StudentAttendanceRepository attendanceRepository;

    @Mock
    private StudentRepository studentRepository;

    private AttendanceService attendanceService;
    private Student student;

    @BeforeEach
    void setUp() {
        attendanceService = new AttendanceService(attendanceRepository, studentRepository);

        User user = new User();
        user.setId(10L);
        user.setFirstName("Aarav");
        user.setLastName("Sharma");
        user.setEmail("student@library.edu");
        user.setActive(true);

        student = new Student();
        student.setId(1L);
        student.setUser(user);
        student.setStudentCode("STU20260001");
        student.setMembershipStatus(MembershipStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should check in active student when no open attendance session exists")
    void testCheckIn_Success() {
        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findFirstOpenSessionByStudentId(1L)).thenReturn(Optional.empty());
        when(attendanceRepository.save(any(StudentAttendance.class))).thenAnswer(inv -> {
            StudentAttendance rec = inv.getArgument(0);
            rec.setId(55L);
            return rec;
        });

        AttendanceDtos.AttendanceResponse response = attendanceService.checkIn(10L, "Reading Hall");

        assertEquals(55L, response.id());
        assertEquals(AttendanceStatus.PRESENT, response.status());
        assertNotNull(response.checkInTime());
        assertNull(response.checkOutTime());
        assertEquals("Reading Hall", response.remarks());
    }

    @Test
    @DisplayName("Should prevent duplicate check-in while an open session already exists")
    void testCheckIn_DuplicateOpenSession_ThrowsException() {
        StudentAttendance open = new StudentAttendance();
        open.setId(50L);
        open.setCheckInTime(LocalDateTime.now().minusMinutes(30));
        open.setStatus(AttendanceStatus.PRESENT);

        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findFirstOpenSessionByStudentId(1L)).thenReturn(Optional.of(open));

        assertThrows(BadRequestException.class, () -> attendanceService.checkIn(10L, "Second entry"));
        verify(attendanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should check out open attendance session and compute duration")
    void testCheckOut_Success() {
        StudentAttendance open = new StudentAttendance();
        open.setId(60L);
        open.setStudent(student);
        open.setAttendanceDate(LocalDate.now());
        open.setCheckInTime(LocalDateTime.now().minusMinutes(45));
        open.setStatus(AttendanceStatus.PRESENT);

        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findFirstOpenSessionByStudentId(1L)).thenReturn(Optional.of(open));
        when(attendanceRepository.save(any(StudentAttendance.class))).thenAnswer(inv -> inv.getArgument(0));

        AttendanceDtos.AttendanceResponse response = attendanceService.checkOut(10L, "Leaving");

        assertEquals(AttendanceStatus.COMPLETED, response.status());
        assertNotNull(response.checkOutTime());
        assertTrue(response.durationMinutes() >= 45);
    }

    @Test
    @DisplayName("Should reject attendance lookup when starting date is after ending date")
    void testGetStudentAttendance_InvalidRange_ThrowsException() {
        LocalDate from = LocalDate.of(2026, 12, 31);
        LocalDate to = LocalDate.of(2026, 12, 1);

        assertThrows(BadRequestException.class, () -> attendanceService.getStudentAttendance(10L, from, to));
        verify(attendanceRepository, never()).findByStudentIdAndDateRange(any(), any(), any());
    }

    @Test
    @DisplayName("Should filter student attendance by starting and ending dates")
    void testGetStudentAttendance_WithDateRange() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 28);

        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findByStudentIdAndDateRange(1L, from, to)).thenReturn(List.of());

        List<AttendanceDtos.AttendanceResponse> list = attendanceService.getStudentAttendance(10L, from, to);
        assertTrue(list.isEmpty());
        verify(attendanceRepository).findByStudentIdAndDateRange(1L, from, to);
    }
}
