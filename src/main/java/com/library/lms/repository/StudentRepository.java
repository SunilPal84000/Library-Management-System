package com.library.lms.repository;

import com.library.lms.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByUserId(Long userId);
    Optional<Student> findByUserEmailIgnoreCase(String email);
    Optional<Student> findByStudentCode(String studentCode);
    boolean existsByStudentCode(String studentCode);

    @Query("""
        SELECT s FROM Student s JOIN FETCH s.user u
        WHERE (:q IS NULL OR :q = '' OR
               LOWER(u.firstName) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(u.lastName) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(s.studentCode) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(COALESCE(s.department, '')) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY s.createdAt DESC
    """)
    List<Student> searchStudents(@Param("q") String query);
}
