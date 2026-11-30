package com.library.lms.repository;

import com.library.lms.entity.Fine;
import com.library.lms.entity.FineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface FineRepository extends JpaRepository<Fine, Long> {

    @Query("SELECT f FROM Fine f JOIN FETCH f.student s JOIN FETCH s.user LEFT JOIN FETCH f.bookIssue bi LEFT JOIN FETCH bi.book WHERE s.id = :studentId ORDER BY f.createdAt DESC")
    List<Fine> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT f FROM Fine f JOIN FETCH f.student s JOIN FETCH s.user LEFT JOIN FETCH f.bookIssue bi LEFT JOIN FETCH bi.book ORDER BY f.createdAt DESC")
    List<Fine> findAllWithDetails();

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount), 0) FROM Fine f WHERE f.status = 'PENDING'")
    BigDecimal sumPendingFines();

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount), 0) FROM Fine f WHERE f.student.id = :studentId AND f.status = 'PENDING'")
    BigDecimal sumPendingFinesByStudent(@Param("studentId") Long studentId);
}
