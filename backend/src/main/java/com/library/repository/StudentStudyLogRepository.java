package com.library.repository;

import com.library.entity.StudentStudyLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface StudentStudyLogRepository extends JpaRepository<StudentStudyLog, Long> {

    @Query("""
        SELECT l FROM StudentStudyLog l
        JOIN FETCH l.student s JOIN FETCH s.user
        WHERE l.student.id = :studentId
          AND l.studyDate BETWEEN :fromDate AND :toDate
        ORDER BY l.studyDate DESC, l.id DESC
    """)
    List<StudentStudyLog> findByStudentIdAndDateBetween(@Param("studentId") Long studentId,
                                                        @Param("fromDate") LocalDate fromDate,
                                                        @Param("toDate") LocalDate toDate);
}
