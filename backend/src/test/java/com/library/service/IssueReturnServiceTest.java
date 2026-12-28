package com.library.service;

import com.library.config.LibraryProperties;
import com.library.dto.IssueReturnDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IssueReturnServiceTest {

    @Mock
    private BookIssueRepository issueRepository;

    @Mock
    private BookReturnRepository returnRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FineRepository fineRepository;

    private LibraryProperties libraryProperties;
    private IssueReturnService issueReturnService;

    private User studentUser;
    private Student student;
    private User staffUser;
    private Book book;
    private BookIssue activeIssue;

    @BeforeEach
    void setUp() {
        libraryProperties = new LibraryProperties();
        libraryProperties.setMaxBooksPerStudent(4);
        libraryProperties.setFinePerDay(new BigDecimal("10.00"));
        libraryProperties.setDefaultIssueDays(14);

        issueReturnService = new IssueReturnService(
                issueRepository, returnRepository, bookRepository,
                studentRepository, userRepository, fineRepository, libraryProperties
        );

        studentUser = new User();
        studentUser.setId(10L);
        studentUser.setFirstName("Test");
        studentUser.setLastName("Student");
        studentUser.setEmail("student@library.edu");
        studentUser.setActive(true);

        student = new Student();
        student.setId(1L);
        student.setUser(studentUser);
        student.setStudentCode("STU20260001");
        student.setMembershipStatus(MembershipStatus.ACTIVE);

        staffUser = new User();
        staffUser.setId(2L);
        staffUser.setFirstName("Head");
        staffUser.setLastName("Librarian");
        staffUser.setEmail("librarian@library.edu");
        staffUser.setActive(true);

        book = new Book();
        book.setId(10L);
        book.setTitle("Clean Code");
        book.setIsbn("978-0132350884");
        book.setQuantity(3);
        book.setAvailableQuantity(2);

        activeIssue = new BookIssue();
        activeIssue.setId(100L);
        activeIssue.setStudent(student);
        activeIssue.setBook(book);
        activeIssue.setIssueDate(LocalDate.now().minusDays(20));
        activeIssue.setDueDate(LocalDate.now().minusDays(6)); // Overdue by 6 days
        activeIssue.setStatus(IssueStatus.ISSUED);
    }

    @Test
    @DisplayName("Should issue book when available copies and student eligibility are valid")
    void testIssueBook_Success() {
        IssueReturnDtos.IssueBookRequest request = new IssueReturnDtos.IssueBookRequest(
                10L, 1L, LocalDate.now().plusDays(14), "First semester issue"
        );

        when(bookRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(book));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(issueRepository.countByStudentIdAndStatusIn(eq(1L), any())).thenReturn(1L);
        when(issueRepository.existsByStudentIdAndBookIdAndStatusIn(eq(1L), eq(10L), any())).thenReturn(false);
        when(issueRepository.save(any(BookIssue.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IssueReturnDtos.BookIssueResponse response = issueReturnService.issueBook(request, 2L);

        assertNotNull(response);
        assertEquals(1, book.getAvailableQuantity()); // 2 - 1 = 1
        verify(bookRepository, times(1)).save(book);
        verify(issueRepository, times(1)).save(any(BookIssue.class));
    }

    @Test
    @DisplayName("Should throw BadRequestException when book has no copies available")
    void testIssueBook_NoCopiesAvailable() {
        book.setAvailableQuantity(0);

        IssueReturnDtos.IssueBookRequest request = new IssueReturnDtos.IssueBookRequest(
                10L, 1L, LocalDate.now().plusDays(14), "No copies"
        );

        when(bookRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(book));

        assertThrows(BadRequestException.class, () -> issueReturnService.issueBook(request, 2L));
        verify(issueRepository, never()).save(any(BookIssue.class));
    }

    @Test
    @DisplayName("Should throw BadRequestException when due date is before today")
    void testIssueBook_PastDueDate_ThrowsException() {
        IssueReturnDtos.IssueBookRequest request = new IssueReturnDtos.IssueBookRequest(
                10L, 1L, LocalDate.now().minusDays(1), "Backdated due date"
        );

        assertThrows(BadRequestException.class, () -> issueReturnService.issueBook(request, 2L));
        verify(issueRepository, never()).save(any(BookIssue.class));
    }

    @Test
    @DisplayName("Should return book, assess overdue fine and restore available copies")
    void testReturnBook_OverdueWithFine() {
        IssueReturnDtos.ReturnBookRequest request = new IssueReturnDtos.ReturnBookRequest(
                100L, BookCondition.GOOD, BigDecimal.ZERO, "Returned late"
        );

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));
        when(bookRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(book));
        when(returnRepository.findByBookIssueId(100L)).thenReturn(Optional.empty());
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(returnRepository.save(any(BookReturn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IssueReturnDtos.BookReturnResponse response = issueReturnService.returnBook(request, 2L);

        assertNotNull(response);
        assertEquals(IssueStatus.RETURNED, activeIssue.getStatus());
        assertEquals(3, book.getAvailableQuantity()); // 2 + 1 = 3
        assertEquals(6, response.lateDays()); // 6 days overdue
        assertEquals(new BigDecimal("60.00"), response.fineAmount()); // 6 * 10 = 60.00
        verify(fineRepository, times(1)).save(any(Fine.class));
        verify(bookRepository, times(1)).save(book);
    }

    @Test
    @DisplayName("Should prevent duplicate return on already returned issue")
    void testReturnBook_DuplicateReturn_ThrowsException() {
        activeIssue.setStatus(IssueStatus.RETURNED);
        IssueReturnDtos.ReturnBookRequest request = new IssueReturnDtos.ReturnBookRequest(
                100L, BookCondition.GOOD, BigDecimal.ZERO, "Second return attempt"
        );

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));

        assertThrows(BadRequestException.class, () -> issueReturnService.returnBook(request, 2L));
        verify(returnRepository, never()).save(any(BookReturn.class));
    }

    @Test
    @DisplayName("Should not restore available copies when returned book is marked LOST")
    void testReturnBook_LostBook_DoesNotRestoreQuantity() {
        IssueReturnDtos.ReturnBookRequest request = new IssueReturnDtos.ReturnBookRequest(
                100L, BookCondition.LOST, new BigDecimal("500.00"), "Student lost book"
        );

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));
        when(bookRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(book));
        when(returnRepository.findByBookIssueId(100L)).thenReturn(Optional.empty());
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(returnRepository.save(any(BookReturn.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IssueReturnDtos.BookReturnResponse response = issueReturnService.returnBook(request, 2L);

        assertEquals(IssueStatus.RETURNED, activeIssue.getStatus());
        assertEquals(2, book.getAvailableQuantity()); // Remains 2 since copy was LOST
        assertEquals(new BigDecimal("560.00"), response.fineAmount()); // 60 late + 500 lost
        verify(bookRepository, never()).save(book);
        verify(fineRepository, times(2)).save(any(Fine.class));
    }

    @Test
    @DisplayName("Should reissue active book for student, record reissue date, and extend due date")
    void testReissueBookForStudent_Success() {
        activeIssue.setDueDate(LocalDate.now().plusDays(5));
        activeIssue.setReissueCount(0);

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));
        when(issueRepository.save(any(BookIssue.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IssueReturnDtos.BookIssueResponse response = issueReturnService.reissueBookForStudent(100L, 10L);

        assertEquals(LocalDate.now(), response.reissueDate());
        assertEquals(1, response.reissueCount());
        assertEquals(LocalDate.now().plusDays(5 + 14), response.dueDate());
        verify(issueRepository, times(1)).save(activeIssue);
    }

    @Test
    @DisplayName("Should reject student reissue when maximum reissue limit (2) is reached")
    void testReissueBookForStudent_MaxLimitReached_ThrowsException() {
        activeIssue.setDueDate(LocalDate.now().plusDays(7));
        activeIssue.setReissueCount(2);

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));

        assertThrows(BadRequestException.class, () -> issueReturnService.reissueBookForStudent(100L, 10L));
        verify(issueRepository, never()).save(any(BookIssue.class));
    }

    @Test
    @DisplayName("Should reject student reissue when book loan is already overdue")
    void testReissueBookForStudent_Overdue_ThrowsException() {
        activeIssue.setDueDate(LocalDate.now().minusDays(2));

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));

        assertThrows(BadRequestException.class, () -> issueReturnService.reissueBookForStudent(100L, 10L));
        verify(issueRepository, never()).save(any(BookIssue.class));
    }

    @Test
    @DisplayName("Should automatically mark expired issue as OVERDUE and create pending fine")
    void testSyncOverdueFines_CreatesAutomaticFine() {
        activeIssue.setDueDate(LocalDate.now().minusDays(4));
        activeIssue.setStatus(IssueStatus.ISSUED);

        when(issueRepository.findExpiredActiveIssues(any(LocalDate.class))).thenReturn(java.util.List.of(activeIssue));
        when(fineRepository.findFirstByBookIssueIdAndFineTypeOrderByIdAsc(100L, FineType.LATE_RETURN))
                .thenReturn(Optional.empty());
        when(fineRepository.save(any(Fine.class))).thenAnswer(inv -> inv.getArgument(0));

        int updated = issueReturnService.syncOverdueFines();

        assertEquals(1, updated);
        assertEquals(IssueStatus.OVERDUE, activeIssue.getStatus());
        verify(issueRepository, times(1)).save(activeIssue);
        verify(fineRepository, times(1)).save(argThat(f ->
                f.getAmount().compareTo(new BigDecimal("40.00")) == 0
                        && f.getStatus() == FineStatus.PENDING
                        && f.getFineType() == FineType.LATE_RETURN));
    }

    @Test
    @DisplayName("Should update existing pending fine without creating duplicate when overdue days increase")
    void testSyncOverdueFines_UpdatesExistingPendingFineWithoutDuplicate() {
        activeIssue.setDueDate(LocalDate.now().minusDays(5));
        activeIssue.setStatus(IssueStatus.OVERDUE);

        Fine existing = new Fine();
        existing.setId(77L);
        existing.setStudent(student);
        existing.setBookIssue(activeIssue);
        existing.setFineType(FineType.LATE_RETURN);
        existing.setAmount(new BigDecimal("20.00"));
        existing.setPaidAmount(BigDecimal.ZERO);
        existing.setStatus(FineStatus.PENDING);

        when(issueRepository.findExpiredActiveIssues(any(LocalDate.class))).thenReturn(java.util.List.of(activeIssue));
        when(fineRepository.findFirstByBookIssueIdAndFineTypeOrderByIdAsc(100L, FineType.LATE_RETURN))
                .thenReturn(Optional.of(existing));

        int updated = issueReturnService.syncOverdueFines();

        assertEquals(1, updated);
        assertEquals(new BigDecimal("50.00"), existing.getAmount());
        verify(fineRepository, times(1)).save(existing);
    }

    @Test
    @DisplayName("Should reuse auto-applied pending fine on return instead of creating duplicate fine")
    void testReturnBook_DoesNotDuplicateAutoFine() {
        activeIssue.setStatus(IssueStatus.OVERDUE); // already due 6 days ago in setUp() -> ₹60
        Fine existing = new Fine();
        existing.setId(88L);
        existing.setStudent(student);
        existing.setBookIssue(activeIssue);
        existing.setFineType(FineType.LATE_RETURN);
        existing.setAmount(new BigDecimal("60.00"));
        existing.setPaidAmount(BigDecimal.ZERO);
        existing.setStatus(FineStatus.PENDING);

        when(issueRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(activeIssue));
        when(bookRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(book));
        when(returnRepository.findByBookIssueId(100L)).thenReturn(Optional.empty());
        when(userRepository.findById(2L)).thenReturn(Optional.of(staffUser));
        when(fineRepository.findFirstByBookIssueIdAndFineTypeOrderByIdAsc(100L, FineType.LATE_RETURN))
                .thenReturn(Optional.of(existing));
        when(returnRepository.save(any(BookReturn.class))).thenAnswer(inv -> inv.getArgument(0));

        IssueReturnDtos.ReturnBookRequest req = new IssueReturnDtos.ReturnBookRequest(
                100L, BookCondition.GOOD, BigDecimal.ZERO, "Returned after auto fine"
        );
        IssueReturnDtos.BookReturnResponse response = issueReturnService.returnBook(req, 2L);

        assertEquals(new BigDecimal("60.00"), response.fineAmount());
        verify(fineRepository, never()).save(any(Fine.class));
    }
}
