package com.library.repository;

import com.library.entity.BookIssue;
import com.library.entity.IssueStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookIssueRepository extends JpaRepository<BookIssue, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bi FROM BookIssue bi WHERE bi.id = :id")
    Optional<BookIssue> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBookId(Long bookId);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH b.category JOIN FETCH bi.student s JOIN FETCH s.user ORDER BY bi.createdAt DESC")
    List<BookIssue> findAllWithDetails();

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH b.category JOIN FETCH bi.student s JOIN FETCH s.user WHERE s.id = :studentId ORDER BY bi.createdAt DESC")
    List<BookIssue> findByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH b.category JOIN FETCH bi.student s JOIN FETCH s.user WHERE bi.status = :status ORDER BY bi.createdAt DESC")
    List<BookIssue> findByStatusWithDetails(@Param("status") IssueStatus status);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH b.category JOIN FETCH bi.student s JOIN FETCH s.user WHERE (bi.status = 'OVERDUE' OR (bi.status = 'ISSUED' AND bi.dueDate < :today)) ORDER BY bi.dueDate ASC")
    List<BookIssue> findOverdueWithDetails(@Param("today") LocalDate today);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH b.category JOIN FETCH bi.student s JOIN FETCH s.user WHERE bi.issueDate >= :from AND bi.issueDate <= :to ORDER BY bi.issueDate DESC")
    List<BookIssue> findIssuesBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    long countByStatus(IssueStatus status);

    long countByStatusIn(Collection<IssueStatus> statuses);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH bi.student s JOIN FETCH s.user WHERE (bi.status = 'ISSUED' OR bi.status = 'OVERDUE') AND bi.dueDate IS NOT NULL AND bi.dueDate < :today")
    List<BookIssue> findExpiredActiveIssues(@Param("today") LocalDate today);

    @Query("SELECT bi FROM BookIssue bi JOIN FETCH bi.book b JOIN FETCH bi.student s JOIN FETCH s.user WHERE s.id = :studentId AND (bi.status = 'ISSUED' OR bi.status = 'OVERDUE') AND bi.dueDate IS NOT NULL AND bi.dueDate < :today")
    List<BookIssue> findExpiredActiveIssuesForStudent(@Param("studentId") Long studentId, @Param("today") LocalDate today);

    @Query("SELECT COUNT(bi) FROM BookIssue bi WHERE bi.status = 'OVERDUE' OR (bi.status = 'ISSUED' AND bi.dueDate < :today)")
    long countOverdueBooks(@Param("today") LocalDate today);

    boolean existsByStudentIdAndBookIdAndStatusIn(Long studentId, Long bookId, Collection<IssueStatus> statuses);

    long countByStudentIdAndStatusIn(Long studentId, Collection<IssueStatus> statuses);

    @Query("SELECT COUNT(bi) FROM BookIssue bi WHERE bi.student.id = :studentId AND (bi.status = 'OVERDUE' OR (bi.status = 'ISSUED' AND bi.dueDate < :today))")
    long countOverdueByStudent(@Param("studentId") Long studentId, @Param("today") LocalDate today);
}
