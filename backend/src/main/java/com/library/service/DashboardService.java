package com.library.service;

import com.library.dto.DashboardDtos;
import com.library.dto.IssueReturnDtos;
import com.library.dto.PaymentDtos;
import com.library.entity.IssueStatus;
import com.library.entity.RoleName;
import com.library.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final BookRepository bookRepository;
    private final StudentRepository studentRepository;
    private final LibrarianRepository librarianRepository;
    private final BookIssueRepository issueRepository;
    private final PaymentRepository paymentRepository;
    private final FineRepository fineRepository;
    private final ActivityLogRepository activityLogRepository;
    private final PaymentService paymentService;
    private final IssueReturnService issueReturnService;

    public DashboardService(BookRepository bookRepository, StudentRepository studentRepository,
                            LibrarianRepository librarianRepository, BookIssueRepository issueRepository,
                            PaymentRepository paymentRepository, FineRepository fineRepository,
                            ActivityLogRepository activityLogRepository, PaymentService paymentService,
                            IssueReturnService issueReturnService) {
        this.bookRepository = bookRepository;
        this.studentRepository = studentRepository;
        this.librarianRepository = librarianRepository;
        this.issueRepository = issueRepository;
        this.paymentRepository = paymentRepository;
        this.fineRepository = fineRepository;
        this.activityLogRepository = activityLogRepository;
        this.paymentService = paymentService;
        this.issueReturnService = issueReturnService;
    }

    public DashboardDtos.AdminDashboardResponse getAdminDashboard() {
        long totalTitles = bookRepository.count();
        long totalCopies = bookRepository.sumTotalCopies();
        long availableCopies = bookRepository.sumAvailableCopies();
        long issuedBooks = issueRepository.countByStatusIn(List.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
        long overdueBooks = issueRepository.countOverdueBooks(LocalDate.now());
        long totalStudents = studentRepository.count();
        long totalLibrarians = librarianRepository.count();
        BigDecimal totalRevenue = paymentRepository.sumSuccessfulPayments();
        BigDecimal pendingFines = fineRepository.sumPendingFines();

        Map<String, Long> booksByCategory = new LinkedHashMap<>();
        bookRepository.countBooksByCategory().forEach(row ->
                booksByCategory.put((String) row[0], (Long) row[1]));

        Map<String, BigDecimal> revenueByType = new LinkedHashMap<>();
        paymentRepository.sumRevenueByPaymentType().forEach(row ->
                revenueByType.put(row[0].toString(), (BigDecimal) row[1]));

        List<PaymentDtos.PaymentResponse> recentTx = paymentService.getAllPayments().stream().limit(8).toList();

        return new DashboardDtos.AdminDashboardResponse(
                totalTitles, totalCopies, availableCopies, issuedBooks, overdueBooks,
                totalStudents, totalLibrarians, totalRevenue, pendingFines,
                recentTx, booksByCategory, revenueByType
        );
    }

    public DashboardDtos.LibrarianDashboardResponse getLibrarianDashboard() {
        long totalTitles = bookRepository.count();
        long availableCopies = bookRepository.sumAvailableCopies();
        long issuedBooks = issueRepository.countByStatusIn(List.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
        long overdueBooks = issueRepository.countOverdueBooks(LocalDate.now());
        long pendingRequests = issueRepository.countByStatus(IssueStatus.REQUESTED);
        long totalStudents = studentRepository.count();
        var startOfDay = LocalDate.now().atStartOfDay();
        var endOfDay = LocalDate.now().plusDays(1).atStartOfDay();
        BigDecimal todayCollections = paymentRepository.sumSuccessfulPaymentsBetween(startOfDay, endOfDay);

        List<IssueReturnDtos.BookIssueResponse> recentIssues = issueReturnService.getAllIssues(null).stream().limit(10).toList();

        return new DashboardDtos.LibrarianDashboardResponse(
                totalTitles, availableCopies, issuedBooks, overdueBooks, pendingRequests, totalStudents, todayCollections, recentIssues
        );
    }

    public DashboardDtos.StudentDashboardResponse getStudentDashboard(Long studentId) {
        var student = studentRepository.findById(studentId).orElse(null);
        String status = student != null ? student.getMembershipStatus().name() : "INACTIVE";

        long activeCount = issueRepository.countByStudentIdAndStatusIn(studentId, List.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
        long overdueCount = issueRepository.countOverdueByStudent(studentId, LocalDate.now());
        long pendingCount = issueRepository.countByStudentIdAndStatusIn(studentId, List.of(IssueStatus.REQUESTED));
        BigDecimal pendingFines = fineRepository.sumPendingFinesByStudent(studentId);
        BigDecimal totalPaid = paymentRepository.sumSuccessfulPaymentsByStudent(studentId);

        List<IssueReturnDtos.BookIssueResponse> myBooks = issueReturnService.getIssuesForStudent(studentId);
        List<PaymentDtos.ReceiptResponse> myReceipts = paymentService.getReceiptsForStudent(studentId);

        return new DashboardDtos.StudentDashboardResponse(
                activeCount, overdueCount, pendingCount, pendingFines, totalPaid, status, myBooks, myReceipts
        );
    }

    public List<DashboardDtos.ActivityLogResponse> getRecentActivityLogs() {
        return activityLogRepository.findTop50ByOrderByTimestampDesc().stream().map(log ->
                new DashboardDtos.ActivityLogResponse(
                        log.getId(), log.getUser() != null ? log.getUser().getEmail() : "SYSTEM",
                        log.getAction(), log.getModule(), log.getIpAddress(), log.getDetails(), log.getTimestamp()
                )).toList();
    }
}
