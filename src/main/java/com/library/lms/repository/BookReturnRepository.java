package com.library.lms.repository;

import com.library.lms.entity.BookReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BookReturnRepository extends JpaRepository<BookReturn, Long> {
    Optional<BookReturn> findByBookIssueId(Long bookIssueId);

    @Query("SELECT br FROM BookReturn br JOIN FETCH br.bookIssue bi JOIN FETCH bi.book JOIN FETCH bi.student s JOIN FETCH s.user ORDER BY br.createdAt DESC")
    List<BookReturn> findAllWithDetails();
}
