package com.library.lms.repository;

import com.library.lms.entity.Payment;
import com.library.lms.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByPaymentUuid(String paymentUuid);

    @Query("SELECT p FROM Payment p JOIN FETCH p.student s JOIN FETCH s.user ORDER BY p.createdAt DESC")
    List<Payment> findAllWithDetails();

    @Query("SELECT p FROM Payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE s.id = :studentId ORDER BY p.createdAt DESC")
    List<Payment> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS'")
    BigDecimal sumSuccessfulPayments();

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.student.id = :studentId AND p.status = 'SUCCESS'")
    BigDecimal sumSuccessfulPaymentsByStudent(@Param("studentId") Long studentId);

    @Query("SELECT p.paymentType, COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCESS' GROUP BY p.paymentType")
    List<Object[]> sumRevenueByPaymentType();
}
