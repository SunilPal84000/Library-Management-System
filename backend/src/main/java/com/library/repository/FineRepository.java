package com.library.repository;

import com.library.entity.Fine;
import com.library.entity.FineStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface FineRepository extends JpaRepository<Fine, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Fine f WHERE f.id = :id")
    Optional<Fine> findByIdForUpdate(@Param("id") Long id);

    Optional<Fine> findFirstByBookIssueIdAndFineTypeOrderByIdAsc(Long bookIssueId, com.library.entity.FineType fineType);

    @Query("SELECT f FROM Fine f JOIN FETCH f.student s JOIN FETCH s.user LEFT JOIN FETCH f.bookIssue bi LEFT JOIN FETCH bi.book WHERE s.id = :studentId ORDER BY f.createdAt DESC")
    List<Fine> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT f FROM Fine f JOIN FETCH f.student s JOIN FETCH s.user LEFT JOIN FETCH f.bookIssue bi LEFT JOIN FETCH bi.book ORDER BY f.createdAt DESC")
    List<Fine> findAllWithDetails();

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount), 0) FROM Fine f WHERE f.status = 'PENDING'")
    BigDecimal sumPendingFines();

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount), 0) FROM Fine f WHERE f.student.id = :studentId AND f.status = 'PENDING'")
    BigDecimal sumPendingFinesByStudent(@Param("studentId") Long studentId);
}
