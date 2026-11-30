package com.library.lms.repository;

import com.library.lms.entity.Librarian;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LibrarianRepository extends JpaRepository<Librarian, Long> {
    Optional<Librarian> findByUserId(Long userId);
    Optional<Librarian> findByUserEmailIgnoreCase(String email);
    Optional<Librarian> findByEmployeeCode(String employeeCode);
    boolean existsByEmployeeCode(String employeeCode);
}
