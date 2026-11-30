package com.library.lms.service;

import com.library.lms.dto.PaymentDtos;
import com.library.lms.entity.*;
import com.library.lms.exception.BadRequestException;
import com.library.lms.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private FineRepository fineRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReceiptRepository receiptRepository;

    @InjectMocks
    private PaymentService paymentService;

    private User studentUser;
    private Student student;
    private Fine fine;

    @BeforeEach
    void setUp() {
        studentUser = new User();
        studentUser.setId(10L);
        studentUser.setFirstName("Alice");
        studentUser.setLastName("Sharma");
        studentUser.setEmail("alice@student.edu");

        student = new Student();
        student.setId(1L);
        student.setUser(studentUser);
        student.setStudentCode("STU20260001");

        fine = new Fine();
        fine.setId(50L);
        fine.setStudent(student);
        fine.setAmount(new BigDecimal("50.00"));
        fine.setStatus(FineStatus.PENDING);
    }

    @Test
    @DisplayName("Should prevent duplicate transaction reference")
    void testRecordPayment_DuplicateReference_ThrowsException() {
        PaymentDtos.RecordPaymentRequest request = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.FINE_PAYMENT, PaymentMethod.UPI, new BigDecimal("50.00"),
                "UPI-TXN-123456", "Fine payment", 50L
        );

        Payment existingPayment = new Payment();
        existingPayment.setTransactionReference("UPI-TXN-123456");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(paymentRepository.findAll()).thenReturn(List.of(existingPayment));

        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(request, 2L));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Should settle fine and generate receipt when payment is recorded")
    void testRecordPayment_SettlesFineAndGeneratesReceipt() {
        PaymentDtos.RecordPaymentRequest request = new PaymentDtos.RecordPaymentRequest(
                1L, PaymentType.FINE_PAYMENT, PaymentMethod.CASH, new BigDecimal("50.00"),
                "CASH-REF-001", "Counter payment", 50L
        );

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(paymentRepository.findAll()).thenReturn(Collections.emptyList());
        when(fineRepository.findById(50L)).thenReturn(Optional.of(fine));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment p = invocation.getArgument(0);
            p.setId(200L);
            return p;
        });
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(invocation -> {
            Receipt r = invocation.getArgument(0);
            r.setId(300L);
            return r;
        });

        PaymentDtos.PaymentResponse response = paymentService.recordPayment(request, 2L);

        assertNotNull(response);
        assertEquals(FineStatus.PAID, fine.getStatus());
        verify(fineRepository, times(1)).save(fine);
        verify(receiptRepository, times(1)).save(any(Receipt.class));
    }
}
