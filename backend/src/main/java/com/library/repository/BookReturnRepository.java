package com.library.repository;

import com.library.entity.BookReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookReturnRepository extends JpaRepository<BookReturn, Long> {
    Optional<BookReturn> findByBookIssueId(Long bookIssueId);

    @Query("SELECT br FROM BookReturn br JOIN FETCH br.bookIssue bi JOIN FETCH bi.book JOIN FETCH bi.student s JOIN FETCH s.user ORDER BY br.createdAt DESC")
    List<BookReturn> findAllWithDetails();

    @Query("SELECT br FROM BookReturn br JOIN FETCH br.bookIssue bi JOIN FETCH bi.book JOIN FETCH bi.student s JOIN FETCH s.user WHERE br.returnDate >= :from AND br.returnDate <= :to ORDER BY br.returnDate DESC")
    List<BookReturn> findReturnsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
