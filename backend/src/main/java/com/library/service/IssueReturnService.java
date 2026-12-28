package com.library.service;

import com.library.config.LibraryProperties;
import com.library.dto.IssueReturnDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class IssueReturnService {

    private final BookIssueRepository issueRepository;
    private final BookReturnRepository returnRepository;
    private final BookRepository bookRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final FineRepository fineRepository;
    private final LibraryProperties libraryProperties;
    private LibrarySettingRepository settingRepository;

    public IssueReturnService(BookIssueRepository issueRepository, BookReturnRepository returnRepository,
                               BookRepository bookRepository, StudentRepository studentRepository,
                               UserRepository userRepository, FineRepository fineRepository,
                               LibraryProperties libraryProperties) {
        this.issueRepository = issueRepository;
        this.returnRepository = returnRepository;
        this.bookRepository = bookRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.fineRepository = fineRepository;
        this.libraryProperties = libraryProperties;
    }

    @Autowired(required = false)
    public void setSettingRepository(LibrarySettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    private BigDecimal getEffectiveFinePerDay() {
        if (settingRepository != null) {
            return settingRepository.findByKey("FINE_PER_DAY")
                    .map(s -> {
                        try {
                            return new BigDecimal(s.getValue().trim());
                        } catch (NumberFormatException ex) {
                            return libraryProperties.getFinePerDay();
                        }
                    })
                    .orElse(libraryProperties.getFinePerDay());
        }
        return libraryProperties.getFinePerDay();
    }

    private int getEffectiveIntSetting(String key, int fallback) {
        if (settingRepository != null) {
            return settingRepository.findByKey(key)
                    .map(s -> {
                        try {
                            int parsed = Integer.parseInt(s.getValue().trim());
                            return parsed > 0 ? parsed : fallback;
                        } catch (NumberFormatException ex) {
                            return fallback;
                        }
                    })
                    .orElse(fallback);
        }
        return fallback;
    }

    private int getEffectiveDefaultIssueDays() {
        return getEffectiveIntSetting("DEFAULT_ISSUE_DAYS", libraryProperties.getDefaultIssueDays());
    }

    private int getEffectiveMaxBooksPerStudent() {
        return getEffectiveIntSetting("MAX_BOOKS_STUDENT", libraryProperties.getMaxBooksPerStudent());
    }

    private void validateStudentBorrowEligibility(Student student) {
        if (!student.getUser().isActive()) {
            throw new BadRequestException("Student account is inactive/deactivated.");
        }
        if (student.getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new BadRequestException("Student does not have an active membership status (" + student.getMembershipStatus() + ").");
        }
        int maxBooks = getEffectiveMaxBooksPerStudent();
        long activeIssues = issueRepository.countByStudentIdAndStatusIn(
                student.getId(), Set.of(IssueStatus.ISSUED, IssueStatus.OVERDUE));
        if (activeIssues >= maxBooks) {
            throw new BadRequestException("Student has reached maximum allowed active issued books limit (" + maxBooks + ").");
        }
    }

    // ─── Issue Book (Staff) ──────────────────────────────────────────

    @Transactional
    public IssueReturnDtos.BookIssueResponse issueBook(IssueReturnDtos.IssueBookRequest req, Long staffUserId) {
        if (req.dueDate() != null && req.dueDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Due date cannot be earlier than today's issue date.");
        }

        Book book = bookRepository.findByIdForUpdate(req.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + req.bookId()));

        if (book.getAvailableQuantity() < 1) {
            throw new BadRequestException("No available copies of book '" + book.getTitle() + "' in stock.");
        }

        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + req.studentId()));

        validateStudentBorrowEligibility(student);

        boolean alreadyHolding = issueRepository.existsByStudentIdAndBookIdAndStatusIn(
                student.getId(), book.getId(), Set.of(IssueStatus.ISSUED, IssueStatus.REQUESTED, IssueStatus.OVERDUE));
        if (alreadyHolding) {
            throw new BadRequestException("Student already holds or has requested this book.");
        }

        User staff = userRepository.findById(staffUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found: " + staffUserId));

        LocalDate dueDate = req.dueDate() != null ? req.dueDate()
                : LocalDate.now().plusDays(getEffectiveDefaultIssueDays());

        BookIssue issue = new BookIssue();
        issue.setBook(book);
        issue.setStudent(student);
        issue.setIssuedBy(staff);
        issue.setIssueDate(LocalDate.now());
        issue.setDueDate(dueDate);
        issue.setStatus(IssueStatus.ISSUED);
        issue.setRemarks(req.remarks());

        book.setAvailableQuantity(book.getAvailableQuantity() - 1);
        bookRepository.save(book);

        return toIssueResponse(issueRepository.save(issue));
    }

    // ─── Student Request Book ────────────────────────────────────────

    @Transactional
    public IssueReturnDtos.BookIssueResponse requestBook(IssueReturnDtos.StudentRequestBookDto req, Long studentUserId) {
        Student student = studentRepository.findByUserId(studentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found for user: " + studentUserId));

        validateStudentBorrowEligibility(student);

        Book book = bookRepository.findById(req.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + req.bookId()));

        if (book.getAvailableQuantity() < 1) {
            throw new BadRequestException("Sorry, no copies of '" + book.getTitle() + "' are currently available.");
        }

        boolean alreadyHolding = issueRepository.existsByStudentIdAndBookIdAndStatusIn(
                student.getId(), book.getId(), Set.of(IssueStatus.ISSUED, IssueStatus.REQUESTED, IssueStatus.OVERDUE));
        if (alreadyHolding) {
            throw new BadRequestException("You already have an active request or copy of this book.");
        }

        BookIssue issue = new BookIssue();
        issue.setBook(book);
        issue.setStudent(student);
        issue.setStatus(IssueStatus.REQUESTED);
        issue.setRemarks(req.remarks());

        return toIssueResponse(issueRepository.save(issue));
    }

    @Transactional
    public IssueReturnDtos.BookIssueResponse approveRequest(Long issueId, Long staffUserId) {
        BookIssue issue = issueRepository.findByIdForUpdate(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue request not found: " + issueId));

        if (issue.getStatus() != IssueStatus.REQUESTED) {
            throw new BadRequestException("Issue is not in REQUESTED status.");
        }

        validateStudentBorrowEligibility(issue.getStudent());

        Book book = bookRepository.findByIdForUpdate(issue.getBook().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + issue.getBook().getId()));
        if (book.getAvailableQuantity() < 1) {
            throw new BadRequestException("No available copies of '" + book.getTitle() + "' to approve.");
        }

        User staff = userRepository.findById(staffUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found: " + staffUserId));

        issue.setStatus(IssueStatus.ISSUED);
        issue.setIssuedBy(staff);
        issue.setIssueDate(LocalDate.now());
        issue.setDueDate(LocalDate.now().plusDays(getEffectiveDefaultIssueDays()));

        book.setAvailableQuantity(book.getAvailableQuantity() - 1);
        bookRepository.save(book);

        return toIssueResponse(issueRepository.save(issue));
    }

    @Transactional
    public IssueReturnDtos.BookIssueResponse rejectRequest(Long issueId, String reason) {
        BookIssue issue = issueRepository.findByIdForUpdate(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Issue request not found: " + issueId));

        if (issue.getStatus() != IssueStatus.REQUESTED) {
            throw new BadRequestException("Issue is not in REQUESTED status.");
        }

        issue.setStatus(IssueStatus.REJECTED);
        issue.setRemarks(reason);
        return toIssueResponse(issueRepository.save(issue));
    }

    @Transactional
    public IssueReturnDtos.BookIssueResponse reissueBookForStudent(Long issueId, Long studentUserId) {
        BookIssue issue = issueRepository.findByIdForUpdate(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Book issue record not found: " + issueId));

        if (!issue.getStudent().getUser().getId().equals(studentUserId)) {
            throw new BadRequestException("You can only reissue books borrowed under your own account.");
        }
        if (!issue.getStudent().getUser().isActive() || issue.getStudent().getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new BadRequestException("Active membership is required to reissue a book.");
        }
        if (issue.getStatus() == IssueStatus.OVERDUE || (issue.getDueDate() != null && LocalDate.now().isAfter(issue.getDueDate()))) {
            throw new BadRequestException("Overdue books cannot be reissued online. Please return and settle fines at the counter.");
        }
        if (issue.getStatus() != IssueStatus.ISSUED) {
            throw new BadRequestException("Only currently ISSUED books can be reissued (status: " + issue.getStatus() + ").");
        }
        if (issue.getReissueCount() >= 2) {
            throw new BadRequestException("Maximum reissue limit (2) reached for this book loan.");
        }

        LocalDate today = LocalDate.now();
        LocalDate baseDue = issue.getDueDate() != null && issue.getDueDate().isAfter(today)
                ? issue.getDueDate() : today;
        issue.setReissueDate(today);
        issue.setReissueCount(issue.getReissueCount() + 1);
        issue.setDueDate(baseDue.plusDays(getEffectiveDefaultIssueDays()));
        String prefix = issue.getRemarks() != null && !issue.getRemarks().isBlank() ? issue.getRemarks() + " | " : "";
        issue.setRemarks(prefix + "Reissued on " + today + " (#" + issue.getReissueCount() + ")");

        return toIssueResponse(issueRepository.save(issue));
    }

    // ─── Return Book (Staff) ─────────────────────────────────────────

    @Transactional
    public IssueReturnDtos.BookReturnResponse returnBook(IssueReturnDtos.ReturnBookRequest req, Long staffUserId) {
        BookIssue issue = issueRepository.findByIdForUpdate(req.issueId())
                .orElseThrow(() -> new ResourceNotFoundException("Book issue record not found: " + req.issueId()));

        if (issue.getStatus() != IssueStatus.ISSUED && issue.getStatus() != IssueStatus.OVERDUE) {
            throw new BadRequestException("Book issue is not currently marked as ISSUED or OVERDUE.");
        }

        if (returnRepository.findByBookIssueId(issue.getId()).isPresent()) {
            throw new BadRequestException("This book has already been recorded as returned.");
        }

        User staff = userRepository.findById(staffUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found: " + staffUserId));

        LocalDate returnDate = LocalDate.now();
        long lateDays = 0;
        if (issue.getDueDate() != null && returnDate.isAfter(issue.getDueDate())) {
            lateDays = ChronoUnit.DAYS.between(issue.getDueDate(), returnDate);
        }

        BigDecimal finePerDay = getEffectiveFinePerDay();
        BigDecimal lateFine = finePerDay.multiply(BigDecimal.valueOf(lateDays));
        BigDecimal damageFine = req.damageFine() != null ? req.damageFine() : BigDecimal.ZERO;
        BigDecimal totalFine = lateFine.add(damageFine);

        BookReturn bookReturn = new BookReturn();
        bookReturn.setBookIssue(issue);
        bookReturn.setAcceptedBy(staff);
        bookReturn.setReturnDate(returnDate);
        bookReturn.setConditionStatus(req.conditionStatus());
        bookReturn.setLateDays((int) lateDays);
        bookReturn.setFineAmount(totalFine);
        bookReturn.setRemarks(req.remarks());

        issue.setStatus(IssueStatus.RETURNED);
        issueRepository.save(issue);

        // Increase available quantity only if book is not LOST
        Book book = bookRepository.findByIdForUpdate(issue.getBook().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + issue.getBook().getId()));
        if (req.conditionStatus() != BookCondition.LOST) {
            if (book.getAvailableQuantity() >= book.getQuantity()) {
                throw new BadRequestException("Book inventory inconsistency: available quantity already matches total quantity.");
            }
            book.setAvailableQuantity(book.getAvailableQuantity() + 1);
            bookRepository.save(book);
        }

        // Create or update automatic late return fine without creating duplicates
        if (lateFine.compareTo(BigDecimal.ZERO) > 0) {
            String desc = "Overdue late return fine (" + lateDays + " days @ ₹" + finePerDay + "/day)";
            upsertLateReturnFine(issue, lateFine, desc);
        }

        if (damageFine.compareTo(BigDecimal.ZERO) > 0) {
            Fine fine = new Fine();
            fine.setStudent(issue.getStudent());
            fine.setBookIssue(issue);
            fine.setFineType(req.conditionStatus() == BookCondition.LOST ? FineType.BOOK_LOST : FineType.BOOK_DAMAGE);
            fine.setAmount(damageFine);
            fine.setDescription("Fine for book condition (" + req.conditionStatus() + ") on " + book.getTitle());
            fineRepository.save(fine);
        }

        return toReturnResponse(returnRepository.save(bookReturn));
    }

    // ─── Queries ─────────────────────────────────────────────────────

    public List<IssueReturnDtos.BookIssueResponse> getAllIssues(IssueStatus status) {
        if (status == IssueStatus.OVERDUE) {
            return issueRepository.findOverdueWithDetails(LocalDate.now()).stream().map(this::toIssueResponse).toList();
        }
        if (status != null) {
            return issueRepository.findByStatusWithDetails(status).stream().map(this::toIssueResponse).toList();
        }
        return issueRepository.findAllWithDetails().stream().map(this::toIssueResponse).toList();
    }

    public List<IssueReturnDtos.BookIssueResponse> getIssuesForStudent(Long studentId) {
        return issueRepository.findByStudentIdWithDetails(studentId).stream().map(this::toIssueResponse).toList();
    }

    public List<IssueReturnDtos.BookReturnResponse> getAllReturns() {
        return returnRepository.findAllWithDetails().stream().map(this::toReturnResponse).toList();
    }

    public List<IssueReturnDtos.FineResponse> getAllFines() {
        return fineRepository.findAllWithDetails().stream().map(this::toFineResponse).toList();
    }

    public List<IssueReturnDtos.FineResponse> getFinesForStudent(Long studentId) {
        return fineRepository.findByStudentIdWithDetails(studentId).stream().map(this::toFineResponse).toList();
    }

    public IssueReturnDtos.FineCalculationResponse calculateFineForIssue(Long issueId) {
        BookIssue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Book issue record not found: " + issueId));

        long lateDays = 0;
        if (issue.getDueDate() != null && LocalDate.now().isAfter(issue.getDueDate())
                && (issue.getStatus() == IssueStatus.ISSUED || issue.getStatus() == IssueStatus.OVERDUE)) {
            lateDays = ChronoUnit.DAYS.between(issue.getDueDate(), LocalDate.now());
        }

        BigDecimal ratePerDay = getEffectiveFinePerDay();
        BigDecimal calculatedFine = ratePerDay.multiply(BigDecimal.valueOf(lateDays));

        return new IssueReturnDtos.FineCalculationResponse(
                issue.getId(),
                issue.getBook().getTitle(),
                issue.getStudent().getStudentCode(),
                issue.getStudent().getUser().getFullName(),
                issue.getDueDate(),
                lateDays,
                ratePerDay,
                calculatedFine
        );
    }

    @Transactional
    public IssueReturnDtos.FineResponse waiveFine(Long fineId, String reason) {
        Fine fine = fineRepository.findById(fineId)
                .orElseThrow(() -> new ResourceNotFoundException("Fine record not found: " + fineId));
        if (fine.getStatus() != FineStatus.PENDING) {
            throw new BadRequestException("Only PENDING fines can be waived.");
        }
        fine.setStatus(FineStatus.WAIVED);
        if (reason != null && !reason.isBlank()) {
            fine.setDescription((fine.getDescription() != null ? fine.getDescription() + " | " : "") + "Waived: " + reason.trim());
        }
        return toFineResponse(fineRepository.save(fine));
    }

    // ─── Automatic Overdue Fine Sync ─────────────────────────────────

    @Transactional
    public int syncOverdueFines() {
        return syncOverdueIssuesList(issueRepository.findExpiredActiveIssues(LocalDate.now()));
    }

    @Transactional
    public int syncOverdueFinesForStudent(Long studentId) {
        return syncOverdueIssuesList(issueRepository.findExpiredActiveIssuesForStudent(studentId, LocalDate.now()));
    }

    private int syncOverdueIssuesList(List<BookIssue> expiredIssues) {
        if (expiredIssues == null || expiredIssues.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now();
        BigDecimal finePerDay = getEffectiveFinePerDay();
        int updated = 0;

        for (BookIssue issue : expiredIssues) {
            if (issue.getDueDate() == null || !today.isAfter(issue.getDueDate())) {
                continue;
            }
            if (issue.getStatus() == IssueStatus.ISSUED) {
                issue.setStatus(IssueStatus.OVERDUE);
                issueRepository.save(issue);
            }
            long lateDays = ChronoUnit.DAYS.between(issue.getDueDate(), today);
            BigDecimal expectedFine = finePerDay.multiply(BigDecimal.valueOf(lateDays));
            if (expectedFine.compareTo(BigDecimal.ZERO) > 0) {
                String desc = "Automatic overdue fine (" + lateDays + " day" + (lateDays == 1 ? "" : "s") + " @ ₹" + finePerDay + "/day)";
                if (upsertLateReturnFine(issue, expectedFine, desc)) {
                    updated++;
                }
            }
        }
        return updated;
    }

    private boolean upsertLateReturnFine(BookIssue issue, BigDecimal expectedFine, String description) {
        Optional<Fine> existingOpt = fineRepository.findFirstByBookIssueIdAndFineTypeOrderByIdAsc(
                issue.getId(), FineType.LATE_RETURN);

        if (existingOpt.isEmpty()) {
            Fine fine = new Fine();
            fine.setStudent(issue.getStudent());
            fine.setBookIssue(issue);
            fine.setFineType(FineType.LATE_RETURN);
            fine.setAmount(expectedFine);
            fine.setPaidAmount(BigDecimal.ZERO);
            fine.setStatus(FineStatus.PENDING);
            fine.setDescription(description);
            fineRepository.save(fine);
            return true;
        }

        Fine existing = existingOpt.get();
        if (existing.getStatus() == FineStatus.PENDING && existing.getAmount().compareTo(expectedFine) < 0) {
            existing.setAmount(expectedFine);
            existing.setDescription(description);
            fineRepository.save(existing);
            return true;
        }
        if (existing.getStatus() == FineStatus.PAID && existing.getPaidAmount().compareTo(expectedFine) < 0) {
            existing.setAmount(expectedFine);
            existing.setStatus(FineStatus.PENDING);
            existing.setDescription(description);
            fineRepository.save(existing);
            return true;
        }
        return false;
    }

    // ─── Mappers ─────────────────────────────────────────────────────

    public IssueReturnDtos.BookIssueResponse toIssueResponse(BookIssue i) {
        long overdueDays = 0;
        BigDecimal estimatedFine = BigDecimal.ZERO;
        if (i.getDueDate() != null && (i.getStatus() == IssueStatus.ISSUED || i.getStatus() == IssueStatus.OVERDUE)) {
            if (LocalDate.now().isAfter(i.getDueDate())) {
                overdueDays = ChronoUnit.DAYS.between(i.getDueDate(), LocalDate.now());
                estimatedFine = getEffectiveFinePerDay().multiply(BigDecimal.valueOf(overdueDays));
            }
        }
        return new IssueReturnDtos.BookIssueResponse(
                i.getId(), i.getBook().getId(), i.getBook().getTitle(), i.getBook().getIsbn(),
                i.getStudent().getId(), i.getStudent().getStudentCode(), i.getStudent().getUser().getFullName(),
                i.getIssueDate(), i.getDueDate(), i.getReissueDate(), i.getReissueCount(),
                i.getStatus(), overdueDays, estimatedFine, i.getRemarks(), i.getCreatedAt()
        );
    }

    public IssueReturnDtos.BookReturnResponse toReturnResponse(BookReturn r) {
        return new IssueReturnDtos.BookReturnResponse(
                r.getId(), r.getBookIssue().getId(), r.getBookIssue().getBook().getTitle(),
                r.getBookIssue().getStudent().getStudentCode(), r.getBookIssue().getStudent().getUser().getFullName(),
                r.getReturnDate(), r.getConditionStatus(), r.getLateDays(), r.getFineAmount(),
                r.getRemarks(), r.getCreatedAt()
        );
    }

    public IssueReturnDtos.FineResponse toFineResponse(Fine f) {
        return new IssueReturnDtos.FineResponse(
                f.getId(), f.getStudent().getId(), f.getStudent().getStudentCode(),
                f.getStudent().getUser().getFullName(),
                f.getBookIssue() != null ? f.getBookIssue().getId() : null,
                f.getBookIssue() != null ? f.getBookIssue().getBook().getTitle() : null,
                f.getFineType(), f.getAmount(), f.getPaidAmount(), f.getRemainingAmount(),
                f.getStatus(), f.getDescription(), f.getCreatedAt()
        );
    }
}
