package com.library.repository;

import com.library.entity.StudentAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StudentAttendanceRepository extends JpaRepository<StudentAttendance, Long> {

    @Query("""
        SELECT a FROM StudentAttendance a JOIN FETCH a.student s JOIN FETCH s.user
        WHERE a.student.id = :studentId AND a.checkOutTime IS NULL
        ORDER BY a.checkInTime DESC
    """)
    Optional<StudentAttendance> findFirstOpenSessionByStudentId(@Param("studentId") Long studentId);

    @Query("""
        SELECT a FROM StudentAttendance a JOIN FETCH a.student s JOIN FETCH s.user
        WHERE a.student.id = :studentId
          AND (:fromDate IS NULL OR a.attendanceDate >= :fromDate)
          AND (:toDate IS NULL OR a.attendanceDate <= :toDate)
        ORDER BY a.checkInTime DESC
    """)
    List<StudentAttendance> findByStudentIdAndDateRange(@Param("studentId") Long studentId,
                                                        @Param("fromDate") LocalDate fromDate,
                                                        @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT a FROM StudentAttendance a JOIN FETCH a.student s JOIN FETCH s.user
        WHERE (:fromDate IS NULL OR a.attendanceDate >= :fromDate)
          AND (:toDate IS NULL OR a.attendanceDate <= :toDate)
        ORDER BY a.checkInTime DESC
    """)
    List<StudentAttendance> findAllByDateRange(@Param("fromDate") LocalDate fromDate,
                                               @Param("toDate") LocalDate toDate);
}
