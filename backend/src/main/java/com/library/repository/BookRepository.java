package com.library.repository;

import com.library.entity.Book;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    Optional<Book> findByIsbn(String isbn);
    boolean existsByIsbn(String isbn);
    boolean existsByCategoryId(Long categoryId);

    @Query("""
        SELECT b FROM Book b JOIN FETCH b.category c
        WHERE (:q IS NULL OR :q = '' OR
               LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(b.author) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(b.isbn) LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:categoryId IS NULL OR c.id = :categoryId)
          AND (:availableOnly = false OR b.availableQuantity > 0)
        ORDER BY b.createdAt DESC
    """)
    List<Book> searchBooks(@Param("q") String query,
                           @Param("categoryId") Long categoryId,
                           @Param("availableOnly") boolean availableOnly);

    @Query("SELECT COALESCE(SUM(b.quantity), 0) FROM Book b")
    long sumTotalCopies();

    @Query("SELECT COALESCE(SUM(b.availableQuantity), 0) FROM Book b")
    long sumAvailableCopies();

    @Query("SELECT c.name, COUNT(b) FROM Book b JOIN b.category c GROUP BY c.name ORDER BY COUNT(b) DESC")
    List<Object[]> countBooksByCategory();
}
