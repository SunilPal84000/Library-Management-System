package com.library.repository;

import com.library.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByRecoveryEmailIgnoreCase(String recoveryEmail);
    Optional<User> findFirstByPhoneEndingWith(String lastTenDigits);
    List<User> findByPhoneIsNotNull();
    boolean existsByEmailIgnoreCase(String email);
}
