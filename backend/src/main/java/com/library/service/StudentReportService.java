package com.library.service;

import com.library.dto.AttendanceDtos;
import com.library.dto.StudentReportDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.StudentAttendanceRepository;
import com.library.repository.StudentRepository;
import com.library.repository.StudentStudyLogRepository;
import com.library.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class StudentReportService {

    private static final DateTimeFormatter DISPLAY_DATE_FMT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final Set<String> VALID_RATINGS = Set.of("Excellent", "Good", "Average", "Needs Attention");

    private final StudentRepository studentRepository;
    private final StudentAttendanceRepository attendanceRepository;
    private final StudentStudyLogRepository studyLogRepository;
    private final UserRepository userRepository;

    public StudentReportService(StudentRepository studentRepository,
                                StudentAttendanceRepository attendanceRepository,
                                StudentStudyLogRepository studyLogRepository,
                                UserRepository userRepository) {
        this.studentRepository = studentRepository;
        this.attendanceRepository = attendanceRepository;
        this.studyLogRepository = studyLogRepository;
        this.userRepository = userRepository;
    }

    // ─── Study Log CRUD ──────────────────────────────────────────────

    @Transactional
    public StudentReportDtos.StudyLogResponse createStudyLogForStudentUser(Long studentUserId,
                                                                           StudentReportDtos.CreateStudyLogRequest req) {
        Student student = findStudentByUserId(studentUserId);
        return createStudyLogInternal(student, student.getUser(), req);
    }

    @Transactional
    public StudentReportDtos.StudyLogResponse createStudyLogForStudentId(Long studentId,
                                                                         Long actorUserId,
                                                                         StudentReportDtos.CreateStudyLogRequest req) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        User actor = actorUserId != null
                ? userRepository.findById(actorUserId).orElse(null)
                : null;
        return createStudyLogInternal(student, actor, req);
    }

    private StudentReportDtos.StudyLogResponse createStudyLogInternal(Student student,
                                                                      User recorder,
                                                                      StudentReportDtos.CreateStudyLogRequest req) {
        int assigned = req.homeworkAssigned() != null ? req.homeworkAssigned() : 0;
        int completed = req.homeworkCompleted() != null ? req.homeworkCompleted() : 0;
        if (completed > assigned) {
            throw new BadRequestException("Homework completed cannot exceed homework assigned.");
        }

        if (req.testMarksObtained() != null && req.testMaxMarks() == null) {
            throw new BadRequestException("Maximum marks must be provided when entering test marks.");
        }
        if (req.testMarksObtained() == null && req.testMaxMarks() != null) {
            throw new BadRequestException("Marks obtained must be provided when specifying maximum marks.");
        }
        if (req.testMarksObtained() != null && req.testMarksObtained().compareTo(req.testMaxMarks()) > 0) {
            throw new BadRequestException("Marks obtained cannot exceed maximum marks.");
        }

        String rating = normalizeRating(req.performanceRating());

        StudentStudyLog log = new StudentStudyLog();
        log.setStudent(student);
        log.setStudyDate(req.studyDate());
        log.setSubjectName(req.subjectName().trim());
        log.setStudyHours(req.studyHours().setScale(2, RoundingMode.HALF_UP));
        log.setHomeworkAssigned(assigned);
        log.setHomeworkCompleted(completed);
        log.setTestName(trimToNull(req.testName()));
        log.setTestMarksObtained(req.testMarksObtained());
        log.setTestMaxMarks(req.testMaxMarks());
        log.setPerformanceRating(rating);
        log.setRemarks(trimToNull(req.remarks()));
        log.setRecordedBy(recorder);

        return toStudyLogResponse(studyLogRepository.save(log));
    }

    @Transactional
    public void deleteStudyLog(Long logId, Long actorUserId, boolean isAdmin) {
        StudentStudyLog log = studyLogRepository.findById(logId)
                .orElseThrow(() -> new ResourceNotFoundException("Study log entry not found: " + logId));
        if (!isAdmin && !log.getStudent().getUser().getId().equals(actorUserId)) {
            throw new BadRequestException("You can only delete your own study log entries.");
        }
        studyLogRepository.delete(log);
    }

    @Transactional
    public AttendanceDtos.AttendanceResponse markAttendanceByAdmin(Long studentId,
                                                                   StudentReportDtos.AdminAttendanceMarkRequest req) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        LocalDate date = req.attendanceDate();
        LocalDateTime checkIn = req.checkInTime() != null ? req.checkInTime() : date.atTime(9, 0);
        LocalDateTime checkOut = req.checkOutTime() != null ? req.checkOutTime() : checkIn.plusHours(6);

        if (checkOut.isBefore(checkIn)) {
            throw new BadRequestException("Check-out time cannot be before check-in time.");
        }

        List<StudentAttendance> existing = attendanceRepository.findByStudentIdAndDateRange(studentId, date, date);
        if (!existing.isEmpty()) {
            throw new BadRequestException("Attendance is already recorded for this student on " + date + ".");
        }

        StudentAttendance rec = new StudentAttendance();
        rec.setStudent(student);
        rec.setAttendanceDate(date);
        rec.setCheckInTime(checkIn);
        rec.setCheckOutTime(checkOut);
        rec.setStatus(AttendanceStatus.COMPLETED);
        rec.setRemarks(trimToNull(req.remarks()) != null ? trimToNull(req.remarks()) : "Marked Present by Admin");

        StudentAttendance saved = attendanceRepository.save(rec);
        long minutes = Duration.between(saved.getCheckInTime(), saved.getCheckOutTime()).toMinutes();
        return new AttendanceDtos.AttendanceResponse(
                saved.getId(), student.getId(), student.getStudentCode(),
                student.getUser().getFullName(), saved.getAttendanceDate(),
                saved.getCheckInTime(), saved.getCheckOutTime(), minutes,
                saved.getStatus(), saved.getRemarks()
        );
    }

    // ─── Daily Student Report ────────────────────────────────────────

    public StudentReportDtos.DailyStudentReportResponse getDailyReportForStudentUser(Long studentUserId, LocalDate date) {
        Student student = findStudentByUserId(studentUserId);
        return buildDailyReport(student, date != null ? date : LocalDate.now());
    }

    public StudentReportDtos.DailyStudentReportResponse getDailyReportByStudentId(Long studentId, LocalDate date) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        return buildDailyReport(student, date != null ? date : LocalDate.now());
    }

    private StudentReportDtos.DailyStudentReportResponse buildDailyReport(Student student, LocalDate date) {
        List<StudentAttendance> attendanceList = attendanceRepository.findByStudentIdAndDateRange(student.getId(), date, date);
        List<StudentStudyLog> studyLogs = studyLogRepository.findByStudentIdAndDateBetween(student.getId(), date, date);

        boolean isPresent = !attendanceList.isEmpty();
        String attendanceStatus = isPresent ? "Present" : "Absent";

        LocalDateTime earliestIn = attendanceList.stream()
                .map(StudentAttendance::getCheckInTime)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);

        LocalDateTime latestOut = attendanceList.stream()
                .map(StudentAttendance::getCheckOutTime)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        long totalAttendanceMinutes = 0;
        for (StudentAttendance a : attendanceList) {
            if (a.getCheckInTime() != null && a.getCheckOutTime() != null) {
                totalAttendanceMinutes += Math.max(0, Duration.between(a.getCheckInTime(), a.getCheckOutTime()).toMinutes());
            }
        }

        // Aggregate subject-wise breakdown cleanly (preserving insertion order)
        Map<String, List<StudentStudyLog>> bySubject = new LinkedHashMap<>();
        BigDecimal totalStudyHours = BigDecimal.ZERO;
        int totalHwAssigned = 0;
        int totalHwCompleted = 0;

        for (StudentStudyLog l : studyLogs) {
            totalStudyHours = totalStudyHours.add(l.getStudyHours());
            totalHwAssigned += l.getHomeworkAssigned();
            totalHwCompleted += l.getHomeworkCompleted();
            String normalizedKey = l.getSubjectName().trim();
            bySubject.computeIfAbsent(normalizedKey, k -> new ArrayList<>()).add(l);
        }

        List<StudentReportDtos.SubjectDailySummary> subjectBreakdown = new ArrayList<>();
        for (Map.Entry<String, List<StudentStudyLog>> entry : bySubject.entrySet()) {
            BigDecimal subHours = BigDecimal.ZERO;
            int subHwDone = 0;
            int subHwTotal = 0;
            List<String> testSummaries = new ArrayList<>();
            String rating = "Good";
            for (StudentStudyLog l : entry.getValue()) {
                subHours = subHours.add(l.getStudyHours());
                subHwDone += l.getHomeworkCompleted();
                subHwTotal += l.getHomeworkAssigned();
                rating = l.getPerformanceRating();
                if (l.getTestMarksObtained() != null && l.getTestMaxMarks() != null) {
                    String tName = l.getTestName() != null ? l.getTestName() + ": " : "";
                    testSummaries.add(tName + stripTrailingZero(l.getTestMarksObtained()) + "/" + stripTrailingZero(l.getTestMaxMarks()));
                }
            }
            subjectBreakdown.add(new StudentReportDtos.SubjectDailySummary(
                    entry.getKey(),
                    subHours.setScale(2, RoundingMode.HALF_UP),
                    subHwDone,
                    subHwTotal,
                    testSummaries.isEmpty() ? "-" : String.join(", ", testSummaries),
                    rating
            ));
        }

        String dailyPerformance = computePerformanceLabel(studyLogs, totalStudyHours);
        List<StudentReportDtos.StudyLogResponse> entries = studyLogs.stream().map(this::toStudyLogResponse).toList();

        return new StudentReportDtos.DailyStudentReportResponse(
                student.getId(),
                student.getStudentCode(),
                student.getUser().getFullName(),
                date,
                date.format(DISPLAY_DATE_FMT),
                attendanceStatus,
                earliestIn,
                latestOut,
                isPresent ? totalAttendanceMinutes : null,
                totalStudyHours.setScale(2, RoundingMode.HALF_UP),
                subjectBreakdown.size(),
                totalHwCompleted,
                totalHwAssigned,
                dailyPerformance,
                subjectBreakdown,
                entries
        );
    }

    // ─── Monthly Student Report ──────────────────────────────────────

    public StudentReportDtos.MonthlyStudentReportResponse getMonthlyReportForStudentUser(Long studentUserId,
                                                                                            Integer year,
                                                                                            Integer month) {
        Student student = findStudentByUserId(studentUserId);
        return buildMonthlyReport(student, year, month);
    }

    public StudentReportDtos.MonthlyStudentReportResponse getMonthlyReportByStudentId(Long studentId,
                                                                                        Integer year,
                                                                                        Integer month) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        return buildMonthlyReport(student, year, month);
    }

    private StudentReportDtos.MonthlyStudentReportResponse buildMonthlyReport(Student student, Integer year, Integer month) {
        LocalDate now = LocalDate.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        if (targetMonth < 1 || targetMonth > 12 || targetYear < 2000 || targetYear > 2100) {
            throw new BadRequestException("Invalid month or year specified.");
        }

        YearMonth ym = YearMonth.of(targetYear, targetMonth);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<StudentAttendance> attendanceList = attendanceRepository.findByStudentIdAndDateRange(student.getId(), start, end);
        List<StudentStudyLog> studyLogs = studyLogRepository.findByStudentIdAndDateBetween(student.getId(), start, end);

        Map<LocalDate, List<StudentAttendance>> attendanceByDate = new HashMap<>();
        for (StudentAttendance a : attendanceList) {
            attendanceByDate.computeIfAbsent(a.getAttendanceDate(), k -> new ArrayList<>()).add(a);
        }

        Map<LocalDate, BigDecimal> studyHoursByDate = new HashMap<>();
        for (StudentStudyLog l : studyLogs) {
            studyHoursByDate.merge(l.getStudyDate(), l.getStudyHours(), BigDecimal::add);
        }

        int workingDays = 0;
        Set<LocalDate> presentDates = attendanceByDate.keySet();
        List<StudentReportDtos.MonthlyAttendanceDay> dailyHistory = new ArrayList<>();

        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            LocalDate d = ym.atDay(day);
            boolean workingDay = d.getDayOfWeek() != DayOfWeek.SUNDAY;
            if (workingDay) workingDays++;

            List<StudentAttendance> dayAtt = attendanceByDate.getOrDefault(d, List.of());
            boolean present = !dayAtt.isEmpty();
            String status = present ? "Present" : (workingDay ? "Absent" : "Sunday (Off)");

            LocalDateTime minIn = dayAtt.stream().map(StudentAttendance::getCheckInTime).filter(Objects::nonNull).min(LocalDateTime::compareTo).orElse(null);
            LocalDateTime maxOut = dayAtt.stream().map(StudentAttendance::getCheckOutTime).filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(null);
            long durMin = 0;
            for (StudentAttendance a : dayAtt) {
                if (a.getCheckInTime() != null && a.getCheckOutTime() != null) {
                    durMin += Math.max(0, Duration.between(a.getCheckInTime(), a.getCheckOutTime()).toMinutes());
                }
            }

            dailyHistory.add(new StudentReportDtos.MonthlyAttendanceDay(
                    d,
                    d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    workingDay,
                    status,
                    minIn,
                    maxOut,
                    present ? durMin : null,
                    studyHoursByDate.getOrDefault(d, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            ));
        }

        int presentDays = presentDates.size();
        int absentDays = Math.max(0, workingDays - presentDays);
        BigDecimal attendancePct = workingDays > 0
                ? BigDecimal.valueOf(presentDays * 100.0).divide(BigDecimal.valueOf(workingDays), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Aggregate Monthly Subject Summary & Test Marks
        Map<String, List<StudentStudyLog>> bySubject = new LinkedHashMap<>();
        BigDecimal totalStudyHours = BigDecimal.ZERO;
        int totalHwCompleted = 0;
        int totalHwAssigned = 0;
        List<StudentReportDtos.MonthlyTestResult> testResults = new ArrayList<>();
        List<BigDecimal> allTestPcts = new ArrayList<>();

        for (StudentStudyLog l : studyLogs) {
            totalStudyHours = totalStudyHours.add(l.getStudyHours());
            totalHwCompleted += l.getHomeworkCompleted();
            totalHwAssigned += l.getHomeworkAssigned();
            bySubject.computeIfAbsent(l.getSubjectName().trim(), k -> new ArrayList<>()).add(l);

            if (l.getTestMarksObtained() != null && l.getTestMaxMarks() != null
                    && l.getTestMaxMarks().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal pct = l.getTestMarksObtained()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(l.getTestMaxMarks(), 2, RoundingMode.HALF_UP);
                allTestPcts.add(pct);
                testResults.add(new StudentReportDtos.MonthlyTestResult(
                        l.getId(),
                        l.getStudyDate(),
                        l.getSubjectName(),
                        l.getTestName() != null ? l.getTestName() : l.getSubjectName() + " Assessment",
                        l.getTestMarksObtained(),
                        l.getTestMaxMarks(),
                        pct,
                        l.getPerformanceRating()
                ));
            }
        }

        List<StudentReportDtos.MonthlySubjectSummary> subjectSummaries = new ArrayList<>();
        for (Map.Entry<String, List<StudentStudyLog>> entry : bySubject.entrySet()) {
            BigDecimal subHours = BigDecimal.ZERO;
            int subHwDone = 0;
            int subHwTotal = 0;
            List<BigDecimal> subTests = new ArrayList<>();
            for (StudentStudyLog l : entry.getValue()) {
                subHours = subHours.add(l.getStudyHours());
                subHwDone += l.getHomeworkCompleted();
                subHwTotal += l.getHomeworkAssigned();
                if (l.getTestMarksObtained() != null && l.getTestMaxMarks() != null
                        && l.getTestMaxMarks().compareTo(BigDecimal.ZERO) > 0) {
                    subTests.add(l.getTestMarksObtained().multiply(BigDecimal.valueOf(100))
                            .divide(l.getTestMaxMarks(), 2, RoundingMode.HALF_UP));
                }
            }
            BigDecimal subAvgTest = avgBigDecimals(subTests);
            subjectSummaries.add(new StudentReportDtos.MonthlySubjectSummary(
                    entry.getKey(),
                    subHours.setScale(2, RoundingMode.HALF_UP),
                    entry.getValue().size(),
                    subHwDone,
                    subHwTotal,
                    subTests.size(),
                    subAvgTest
            ));
        }

        BigDecimal avgTestPct = avgBigDecimals(allTestPcts);
        String overallPerformance = computePerformanceLabel(studyLogs, totalStudyHours);
        if ("Not Rated".equals(overallPerformance) && presentDays > 0) {
            overallPerformance = attendancePct.compareTo(new BigDecimal("85.00")) >= 0 ? "Good" : "Needs Attention";
        }

        String progressSummary = String.format(
                "%s attended %d/%d working days (%.2f%%), studied %s hrs across %d subject(s), completed %d/%d homework tasks%s.",
                student.getUser().getFullName(),
                presentDays,
                workingDays,
                attendancePct.doubleValue(),
                stripTrailingZero(totalStudyHours.setScale(2, RoundingMode.HALF_UP)),
                subjectSummaries.size(),
                totalHwCompleted,
                totalHwAssigned,
                avgTestPct != null ? String.format(", with %.2f%% average test score", avgTestPct.doubleValue()) : ""
        );

        return new StudentReportDtos.MonthlyStudentReportResponse(
                student.getId(),
                student.getStudentCode(),
                student.getUser().getFullName(),
                student.getDepartment(),
                student.getSemester(),
                targetYear,
                targetMonth,
                start.format(MONTH_YEAR_FMT),
                presentDays,
                absentDays,
                workingDays,
                attendancePct,
                totalStudyHours.setScale(2, RoundingMode.HALF_UP),
                subjectSummaries.size(),
                totalHwCompleted,
                totalHwAssigned,
                avgTestPct,
                overallPerformance,
                progressSummary,
                subjectSummaries,
                testResults,
                dailyHistory
        );
    }

    // ─── Helpers ─────────────────────────────────────────────────────

    private Student findStudentByUserId(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + userId));
    }

    private String normalizeRating(String rating) {
        if (rating == null || rating.isBlank()) return "Good";
        for (String valid : VALID_RATINGS) {
            if (valid.equalsIgnoreCase(rating.trim())) {
                return valid;
            }
        }
        return "Good";
    }

    private String computePerformanceLabel(List<StudentStudyLog> logs, BigDecimal totalHours) {
        if (logs.isEmpty()) {
            return "Not Rated";
        }
        int scoreSum = 0;
        for (StudentStudyLog l : logs) {
            scoreSum += switch (l.getPerformanceRating()) {
                case "Excellent" -> 4;
                case "Good" -> 3;
                case "Average" -> 2;
                default -> 1;
            };
        }
        double avg = (double) scoreSum / logs.size();
        if (avg >= 3.5 || totalHours.compareTo(new BigDecimal("6.00")) >= 0 && avg >= 3.0) {
            return avg >= 3.5 ? "Excellent" : "Good";
        }
        if (avg >= 2.5) return "Good";
        if (avg >= 1.5) return "Average";
        return "Needs Attention";
    }

    private BigDecimal avgBigDecimals(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) return null;
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) sum = sum.add(v);
        return sum.divide(BigDecimal.valueOf(values.size()), 2, RoundingMode.HALF_UP);
    }

    private String stripTrailingZero(BigDecimal val) {
        if (val == null) return "0";
        return val.stripTrailingZeros().toPlainString();
    }

    private String trimToNull(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim();
    }

    public StudentReportDtos.StudyLogResponse toStudyLogResponse(StudentStudyLog l) {
        return new StudentReportDtos.StudyLogResponse(
                l.getId(),
                l.getStudent().getId(),
                l.getStudent().getStudentCode(),
                l.getStudent().getUser().getFullName(),
                l.getStudyDate(),
                l.getSubjectName(),
                l.getStudyHours(),
                l.getHomeworkAssigned(),
                l.getHomeworkCompleted(),
                l.getTestName(),
                l.getTestMarksObtained(),
                l.getTestMaxMarks(),
                l.getPerformanceRating(),
                l.getRemarks(),
                l.getCreatedAt()
        );
    }
}
