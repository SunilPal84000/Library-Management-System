package com.library.lms.repository;

import com.library.lms.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    Optional<Receipt> findByReceiptNumber(String receiptNumber);
    Optional<Receipt> findByPaymentId(Long paymentId);

    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user ORDER BY r.issuedDate DESC")
    List<Receipt> findAllWithDetails();

    @Query("SELECT r FROM Receipt r JOIN FETCH r.payment p JOIN FETCH p.student s JOIN FETCH s.user WHERE s.id = :studentId ORDER BY r.issuedDate DESC")
    List<Receipt> findByStudentIdWithDetails(@Param("studentId") Long studentId);
}
