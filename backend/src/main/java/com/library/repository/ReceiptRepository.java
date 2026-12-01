package com.library.repository;

import com.library.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE r.id = :id")
    Optional<Receipt> findByIdWithDetails(@Param("id") Long id);

    Optional<Receipt> findByReceiptNumber(String receiptNumber);

    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE UPPER(r.receiptNumber) = UPPER(:receiptNumber)")
    Optional<Receipt> findByReceiptNumberWithDetails(@Param("receiptNumber") String receiptNumber);

    Optional<Receipt> findByPaymentId(Long paymentId);

    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user ORDER BY r.issuedDate DESC")
    List<Receipt> findAllWithDetails();

    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE s.id = :studentId ORDER BY r.issuedDate DESC")
    List<Receipt> findByStudentIdWithDetails(@Param("studentId") Long studentId);
}
