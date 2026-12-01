package com.library.repository;

import com.library.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByPaymentUuid(String paymentUuid);

    boolean existsByTransactionReferenceIgnoreCase(String transactionReference);

    @Query("SELECT p FROM Payment p JOIN FETCH p.student s JOIN FETCH s.user ORDER BY p.createdAt DESC")
    List<Payment> findAllWithDetails();

    @Query("SELECT p FROM Payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE s.id = :studentId ORDER BY p.createdAt DESC")
    List<Payment> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT p FROM Payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE p.status = 'SUCCESS' AND p.paymentDate >= :start AND p.paymentDate < :end ORDER BY p.paymentDate DESC")
    List<Payment> findSuccessfulPaymentsBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS'")
    BigDecimal sumSuccessfulPayments();

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS' AND p.paymentDate >= :start AND p.paymentDate < :end")
    BigDecimal sumSuccessfulPaymentsBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.student.id = :studentId AND p.status = 'SUCCESS'")
    BigDecimal sumSuccessfulPaymentsByStudent(@Param("studentId") Long studentId);

    @Query("SELECT p.paymentType, COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS' GROUP BY p.paymentType")
    List<Object[]> sumRevenueByPaymentType();
}
