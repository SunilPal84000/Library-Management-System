package com.library.service;

import com.library.dto.StudentReportDtos;
import com.library.entity.AttendanceStatus;
import com.library.entity.Student;
import com.library.entity.StudentAttendance;
import com.library.entity.StudentStudyLog;
import com.library.entity.User;
import com.library.exception.BadRequestException;
import com.library.repository.StudentAttendanceRepository;
import com.library.repository.StudentRepository;
import com.library.repository.StudentStudyLogRepository;
import com.library.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentReportServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private StudentAttendanceRepository attendanceRepository;

    @Mock
    private StudentStudyLogRepository studyLogRepository;

    @Mock
    private UserRepository userRepository;

    private StudentReportService studentReportService;
    private Student student;

    @BeforeEach
    void setUp() {
        studentReportService = new StudentReportService(
                studentRepository, attendanceRepository, studyLogRepository, userRepository
        );

        User user = new User();
        user.setId(10L);
        user.setFirstName("Aarav");
        user.setLastName("Verma");
        user.setEmail("student@library.edu");

        student = new Student();
        student.setId(1L);
        student.setUser(user);
        student.setStudentCode("STU20260001");
        student.setDepartment("Computer Science");
        student.setSemester("4th");
    }

    @Test
    @DisplayName("Should build Daily Student Report with Present status, subjects, study hours, homework, and performance")
    void testGetDailyReport_WithAttendanceAndStudyLogs() {
        LocalDate date = LocalDate.of(2026, 12, 28);

        StudentAttendance att = new StudentAttendance();
        att.setId(1L);
        att.setStudent(student);
        att.setAttendanceDate(date);
        att.setCheckInTime(date.atTime(9, 0));
        att.setCheckOutTime(date.atTime(15, 0));
        att.setStatus(AttendanceStatus.COMPLETED);

        StudentStudyLog log1 = buildLog(1L, date, "Java", "2.00", 1, 1, "Good");
        StudentStudyLog log2 = buildLog(2L, date, "DBMS", "2.00", 1, 1, "Good");
        StudentStudyLog log3 = buildLog(3L, date, "HTML/CSS", "2.00", 0, 0, "Good");

        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findByStudentIdAndDateRange(1L, date, date)).thenReturn(List.of(att));
        when(studyLogRepository.findByStudentIdAndDateBetween(1L, date, date)).thenReturn(List.of(log1, log2, log3));

        StudentReportDtos.DailyStudentReportResponse report = studentReportService.getDailyReportForStudentUser(10L, date);

        assertEquals("28 December 2026", report.formattedDate());
        assertEquals("Present", report.attendanceStatus());
        assertEquals(new BigDecimal("6.00"), report.totalStudyHours());
        assertEquals(3, report.subjectsStudied());
        assertEquals(2, report.homeworkCompleted());
        assertEquals(2, report.homeworkAssigned());
        assertEquals("Good", report.dailyPerformance());
        assertEquals(3, report.subjectBreakdown().size());
    }

    @Test
    @DisplayName("Should calculate Monthly Student Report attendance % (24/27 = 88.89%) and study summary")
    void testGetMonthlyReport_CalculatesAttendanceAndSummary() {
        // December 2026 has 31 days with 4 Sundays (6, 13, 20, 27) => 27 working days
        List<StudentAttendance> attendanceList = new ArrayList<>();
        int count = 0;
        for (int day = 1; day <= 31 && count < 24; day++) {
            LocalDate d = LocalDate.of(2026, 12, day);
            if (d.getDayOfWeek().getValue() != 7) {
                StudentAttendance att = new StudentAttendance();
                att.setId((long) day);
                att.setStudent(student);
                att.setAttendanceDate(d);
                att.setCheckInTime(d.atTime(9, 0));
                att.setCheckOutTime(d.atTime(15, 0));
                att.setStatus(AttendanceStatus.COMPLETED);
                attendanceList.add(att);
                count++;
            }
        }

        StudentStudyLog testLog = buildLog(5L, LocalDate.of(2026, 12, 28), "Java", "4.00", 2, 2, "Excellent");
        testLog.setTestName("Java Unit Test");
        testLog.setTestMarksObtained(new BigDecimal("45.00"));
        testLog.setTestMaxMarks(new BigDecimal("50.00"));

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(attendanceRepository.findByStudentIdAndDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(attendanceList);
        when(studyLogRepository.findByStudentIdAndDateBetween(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(testLog));

        StudentReportDtos.MonthlyStudentReportResponse report = studentReportService.getMonthlyReportByStudentId(1L, 2026, 12);

        assertEquals("December 2026", report.monthLabel());
        assertEquals(24, report.presentDays());
        assertEquals(3, report.absentDays());
        assertEquals(27, report.workingDays());
        assertEquals(new BigDecimal("88.89"), report.attendancePercentage());
        assertEquals(new BigDecimal("4.00"), report.totalStudyHours());
        assertEquals(2, report.totalHomeworkCompleted());
        assertEquals(2, report.totalHomeworkAssigned());
        assertEquals(new BigDecimal("90.00"), report.averageTestPercentage());
        assertEquals(1, report.testResults().size());
        assertEquals(31, report.dailyAttendanceHistory().size());
    }

    @Test
    @DisplayName("Should reject study log when homework completed exceeds homework assigned")
    void testCreateStudyLog_InvalidHomework_ThrowsException() {
        StudentReportDtos.CreateStudyLogRequest req = new StudentReportDtos.CreateStudyLogRequest(
                LocalDate.of(2026, 12, 28), "Java", new BigDecimal("2.00"),
                1, 3, null, null, null, "Good", null
        );
        when(studentRepository.findByUserId(10L)).thenReturn(Optional.of(student));

        assertThrows(BadRequestException.class, () -> studentReportService.createStudyLogForStudentUser(10L, req));
        verify(studyLogRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject study log when test marks obtained exceeds max marks")
    void testCreateStudyLog_InvalidMarks_ThrowsException() {
        StudentReportDtos.CreateStudyLogRequest req = new StudentReportDtos.CreateStudyLogRequest(
                LocalDate.of(2026, 12, 28), "DBMS", new BigDecimal("2.00"),
                1, 1, "Quiz 1", new BigDecimal("55"), new BigDecimal("50"), "Good", null
        );
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        assertThrows(BadRequestException.class, () -> studentReportService.createStudyLogForStudentId(1L, 1L, req));
        verify(studyLogRepository, never()).save(any());
    }

    private StudentStudyLog buildLog(Long id, LocalDate date, String subject, String hours, int assigned, int done, String rating) {
        StudentStudyLog log = new StudentStudyLog();
        log.setId(id);
        log.setStudent(student);
        log.setStudyDate(date);
        log.setSubjectName(subject);
        log.setStudyHours(new BigDecimal(hours));
        log.setHomeworkAssigned(assigned);
        log.setHomeworkCompleted(done);
        log.setPerformanceRating(rating);
        return log;
    }
}
