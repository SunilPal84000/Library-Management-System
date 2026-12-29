package com.library.service;

import com.library.config.LibraryProperties;
import com.library.dto.IssueReturnDtos;
import com.library.dto.PaymentDtos;
import com.library.dto.ReportDtos;
import com.library.entity.Book;
import com.library.entity.IssueStatus;
import com.library.entity.Payment;
import com.library.entity.Student;
import com.library.exception.BadRequestException;
import com.library.repository.*;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final PaymentRepository paymentRepository;
    private final ReceiptRepository receiptRepository;
    private final BookRepository bookRepository;
    private final BookIssueRepository issueRepository;
    private final BookReturnRepository returnRepository;
    private final StudentRepository studentRepository;
    private final FineRepository fineRepository;
    private final PaymentService paymentService;
    private final IssueReturnService issueReturnService;
    private final LibraryProperties libraryProperties;

    public ReportService(PaymentRepository paymentRepository, ReceiptRepository receiptRepository,
                         BookRepository bookRepository, BookIssueRepository issueRepository,
                         BookReturnRepository returnRepository, StudentRepository studentRepository,
                         FineRepository fineRepository, PaymentService paymentService,
                         IssueReturnService issueReturnService, LibraryProperties libraryProperties) {
        this.paymentRepository = paymentRepository;
        this.receiptRepository = receiptRepository;
        this.bookRepository = bookRepository;
        this.issueRepository = issueRepository;
        this.returnRepository = returnRepository;
        this.studentRepository = studentRepository;
        this.fineRepository = fineRepository;
        this.paymentService = paymentService;
        this.issueReturnService = issueReturnService;
        this.libraryProperties = libraryProperties;
    }

    public ReportDtos.DailyCollectionReport getDailyCollectionReport(LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        LocalDateTime start = target.atStartOfDay();
        LocalDateTime end = target.plusDays(1).atStartOfDay();

        List<Payment> payments = paymentRepository.findSuccessfulPaymentsBetween(start, end);
        BigDecimal total = BigDecimal.ZERO;
        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        Map<String, BigDecimal> byType = new LinkedHashMap<>();

        for (Payment p : payments) {
            total = total.add(p.getAmount());
            byMethod.merge(p.getPaymentMethod().name(), p.getAmount(), BigDecimal::add);
            byType.merge(p.getPaymentType().name(), p.getAmount(), BigDecimal::add);
        }

        List<PaymentDtos.PaymentResponse> txResponses = payments.stream().map(p -> {
            var r = receiptRepository.findByPaymentId(p.getId()).orElse(null);
            return paymentService.toPaymentResponse(p, r != null ? r.getId() : null, r != null ? r.getReceiptNumber() : null);
        }).toList();

        return new ReportDtos.DailyCollectionReport(target, total, payments.size(), byMethod, byType, txResponses);
    }

    public ReportDtos.MonthlyCollectionReport getMonthlyCollectionReport(int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();

        List<Payment> payments = paymentRepository.findSuccessfulPaymentsBetween(start, end);
        BigDecimal total = BigDecimal.ZERO;
        Map<String, BigDecimal> byMethod = new LinkedHashMap<>();
        Map<String, BigDecimal> byType = new LinkedHashMap<>();
        Map<Integer, BigDecimal> dailyTotals = new LinkedHashMap<>();

        for (Payment p : payments) {
            total = total.add(p.getAmount());
            byMethod.merge(p.getPaymentMethod().name(), p.getAmount(), BigDecimal::add);
            byType.merge(p.getPaymentType().name(), p.getAmount(), BigDecimal::add);
            int day = p.getPaymentDate().getDayOfMonth();
            dailyTotals.merge(day, p.getAmount(), BigDecimal::add);
        }

        return new ReportDtos.MonthlyCollectionReport(year, month, total, payments.size(), byMethod, byType, dailyTotals);
    }

    public List<IssueReturnDtos.BookIssueResponse> getBookIssuesReport(LocalDate from, LocalDate to) {
        if (from != null && to != null) {
            return issueRepository.findIssuesBetween(from, to).stream()
                    .map(issueReturnService::toIssueResponse).toList();
        }
        return issueReturnService.getAllIssues(null);
    }

    public List<IssueReturnDtos.BookReturnResponse> getBookReturnsReport(LocalDate from, LocalDate to) {
        if (from != null && to != null) {
            return returnRepository.findReturnsBetween(from, to).stream()
                    .map(issueReturnService::toReturnResponse).toList();
        }
        return issueReturnService.getAllReturns();
    }

    public List<IssueReturnDtos.BookIssueResponse> getOverdueReport() {
        return issueRepository.findOverdueWithDetails(LocalDate.now()).stream()
                .map(issueReturnService::toIssueResponse).toList();
    }

    public List<ReportDtos.StudentActivityReport> getStudentReports() {
        List<Student> students = studentRepository.findAll();
        return students.stream().map(s -> {
            long activeLoans = issueRepository.countByStudentIdAndStatusIn(s.getId(), List.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
            long totalLoans = issueRepository.findByStudentIdWithDetails(s.getId()).size();
            long overdueLoans = issueRepository.countOverdueByStudent(s.getId(), LocalDate.now());
            BigDecimal pendingFines = fineRepository.sumPendingFinesByStudent(s.getId());
            BigDecimal totalPaid = paymentRepository.sumSuccessfulPaymentsByStudent(s.getId());

            return new ReportDtos.StudentActivityReport(
                    s.getId(), s.getStudentCode(), s.getUser().getFullName(), s.getUser().getEmail(),
                    s.getDepartment(), s.getMembershipStatus().name(),
                    activeLoans, totalLoans, overdueLoans, pendingFines, totalPaid
            );
        }).toList();
    }

    public byte[] exportCsv(String type) {
        StringBuilder sb = new StringBuilder();
        switch (type.toLowerCase()) {
            case "books" -> {
                sb.append("ID,ISBN,Title,Author,Category,Total Quantity,Available Quantity,Shelf\n");
                for (Book b : bookRepository.findAll()) {
                    sb.append(b.getId()).append(",")
                      .append(csv(b.getIsbn())).append(",")
                      .append(csv(b.getTitle())).append(",")
                      .append(csv(b.getAuthor())).append(",")
                      .append(csv(b.getCategory() != null ? b.getCategory().getName() : "")).append(",")
                      .append(b.getQuantity()).append(",")
                      .append(b.getAvailableQuantity()).append(",")
                      .append(csv(b.getShelfLocation())).append("\n");
                }
            }
            case "issues" -> {
                sb.append("Issue ID,Book Title,ISBN,Student Code,Student Name,Issue Date,Due Date,Status,Overdue Days,Estimated Fine\n");
                for (var i : issueReturnService.getAllIssues(null)) {
                    sb.append(i.id()).append(",")
                      .append(csv(i.bookTitle())).append(",")
                      .append(csv(i.bookIsbn())).append(",")
                      .append(csv(i.studentCode())).append(",")
                      .append(csv(i.studentName())).append(",")
                      .append(i.issueDate() != null ? i.issueDate() : "").append(",")
                      .append(i.dueDate() != null ? i.dueDate() : "").append(",")
                      .append(i.status()).append(",")
                      .append(i.overdueDays()).append(",")
                      .append(i.estimatedFine()).append("\n");
                }
            }
            case "returns" -> {
                sb.append("Return ID,Issue ID,Book Title,Student Code,Student Name,Return Date,Condition,Late Days,Fine Amount\n");
                for (var r : issueReturnService.getAllReturns()) {
                    sb.append(r.id()).append(",")
                      .append(r.issueId()).append(",")
                      .append(csv(r.bookTitle())).append(",")
                      .append(csv(r.studentCode())).append(",")
                      .append(csv(r.studentName())).append(",")
                      .append(r.returnDate()).append(",")
                      .append(r.conditionStatus()).append(",")
                      .append(r.lateDays()).append(",")
                      .append(r.fineAmount()).append("\n");
                }
            }
            case "overdue" -> {
                sb.append("Issue ID,Book Title,Student Code,Student Name,Due Date,Overdue Days,Accrued Fine\n");
                for (var o : getOverdueReport()) {
                    sb.append(o.id()).append(",")
                      .append(csv(o.bookTitle())).append(",")
                      .append(csv(o.studentCode())).append(",")
                      .append(csv(o.studentName())).append(",")
                      .append(o.dueDate()).append(",")
                      .append(o.overdueDays()).append(",")
                      .append(o.estimatedFine()).append("\n");
                }
            }
            case "payments" -> {
                sb.append("Receipt No,Payment UUID,Student Code,Student Name,Type,Method,Amount,Reference,Status,Date\n");
                for (var p : paymentService.getAllPayments()) {
                    sb.append(csv(p.receiptNumber())).append(",")
                      .append(csv(p.paymentUuid())).append(",")
                      .append(csv(p.studentCode())).append(",")
                      .append(csv(p.studentName())).append(",")
                      .append(p.paymentType()).append(",")
                      .append(p.paymentMethod()).append(",")
                      .append(p.amount()).append(",")
                      .append(csv(p.transactionReference())).append(",")
                      .append(p.status()).append(",")
                      .append(p.paymentDate() != null ? p.paymentDate() : "").append("\n");
                }
            }
            case "students" -> {
                sb.append("Student ID,Student Code,Full Name,Email,Department,Status,Active Loans,Total Loans,Overdue Loans,Pending Fines,Total Paid\n");
                for (var st : getStudentReports()) {
                    sb.append(st.studentId()).append(",")
                      .append(csv(st.studentCode())).append(",")
                      .append(csv(st.fullName())).append(",")
                      .append(csv(st.email())).append(",")
                      .append(csv(st.department())).append(",")
                      .append(csv(st.membershipStatus())).append(",")
                      .append(st.activeLoans()).append(",")
                      .append(st.totalLoans()).append(",")
                      .append(st.overdueLoans()).append(",")
                      .append(st.pendingFines()).append(",")
                      .append(st.totalPaid()).append("\n");
                }
            }
            default -> throw new BadRequestException("Unsupported CSV report type: " + type + ". Allowed: books, issues, returns, overdue, payments, students");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportPdf(String type) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate(), 32, 32, 32, 32);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(30, 58, 138));
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);

        Paragraph title = new Paragraph(libraryProperties.getName() + " - " + type.toUpperCase() + " REPORT", titleFont);
        doc.add(title);
        doc.add(new Paragraph("Generated On: " + LocalDateTime.now().withNano(0) + "\n\n", subFont));

        switch (type.toLowerCase()) {
            case "daily-collection" -> {
                var report = getDailyCollectionReport(LocalDate.now());
                doc.add(new Paragraph("Date: " + report.date() + "   |   Total Collected: INR " + report.totalAmount() + "   |   Transactions: " + report.transactionCount() + "\n\n", cellFont));
                PdfPTable table = createTable(new String[]{"Receipt #", "Student", "Type", "Method", "Amount (INR)", "Status"}, headFont);
                for (var p : report.transactions()) {
                    addRow(table, cellFont, p.receiptNumber(), p.studentName() + " (" + p.studentCode() + ")", p.paymentType().name(), p.paymentMethod().name(), p.amount().toPlainString(), p.status().name());
                }
                doc.add(table);
            }
            case "overdue" -> {
                var overdue = getOverdueReport();
                PdfPTable table = createTable(new String[]{"Issue ID", "Book Title", "Student", "Due Date", "Late Days", "Estimated Fine"}, headFont);
                for (var o : overdue) {
                    addRow(table, cellFont, "#" + o.id(), o.bookTitle(), o.studentName() + " (" + o.studentCode() + ")", String.valueOf(o.dueDate()), String.valueOf(o.overdueDays()), "INR " + o.estimatedFine());
                }
                doc.add(table);
            }
            case "issues" -> {
                var issues = issueReturnService.getAllIssues(null);
                PdfPTable table = createTable(new String[]{"Issue ID", "Book Title", "Student", "Issue Date", "Due Date", "Status"}, headFont);
                for (var i : issues) {
                    addRow(table, cellFont, "#" + i.id(), i.bookTitle(), i.studentName() + " (" + i.studentCode() + ")", String.valueOf(i.issueDate()), String.valueOf(i.dueDate()), i.status().name());
                }
                doc.add(table);
            }
            case "payments" -> {
                var payments = paymentService.getAllPayments();
                PdfPTable table = createTable(new String[]{"Receipt #", "Student", "Type", "Method", "Amount", "Date"}, headFont);
                for (var p : payments) {
                    addRow(table, cellFont, p.receiptNumber(), p.studentName() + " (" + p.studentCode() + ")", p.paymentType().name(), p.paymentMethod().name(), "INR " + p.amount(), String.valueOf(p.paymentDate()));
                }
                doc.add(table);
            }
            default -> {
                doc.close();
                throw new BadRequestException("Unsupported PDF report type: " + type + ". Allowed: daily-collection, overdue, issues, payments");
            }
        }

        doc.close();
        return out.toByteArray();
    }

    private PdfPTable createTable(String[] headers, Font headFont) {
        PdfPTable table = new PdfPTable(headers.length);
        table.setWidthPercentage(100);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
            cell.setBackgroundColor(new Color(30, 58, 138));
            cell.setPadding(6);
            table.addCell(cell);
        }
        return table;
    }

    private void addRow(PdfPTable table, Font font, String... values) {
        for (String v : values) {
            PdfPCell cell = new PdfPCell(new Phrase(v != null ? v : "-", font));
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private String csv(String val) {
        if (val == null) return "\"\"";
        String safe = val;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
