-- ============================================================================
-- ADVANCED LIBRARY MANAGEMENT SYSTEM - NORMALIZED MYSQL 8.0 SCHEMA
-- Aligned 1:1 with Hibernate 6.5 / JPA 3 Entities (ddl-auto=validate compatible)
-- Character Set: utf8mb4, Collation: utf8mb4_unicode_ci
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `library_management`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `library_management`;

SET FOREIGN_KEY_CHECKS = 0;

-- Drop in reverse dependency order for clean idempotency
DROP TABLE IF EXISTS `student_study_logs`;
DROP TABLE IF EXISTS `student_attendance`;
DROP TABLE IF EXISTS `activity_logs`;
DROP TABLE IF EXISTS `password_reset_tokens`;
DROP TABLE IF EXISTS `receipts`;
DROP TABLE IF EXISTS `payments`;
DROP TABLE IF EXISTS `fines`;
DROP TABLE IF EXISTS `book_returns`;
DROP TABLE IF EXISTS `book_issues`;
DROP TABLE IF EXISTS `books`;
DROP TABLE IF EXISTS `categories`;
DROP TABLE IF EXISTS `librarians`;
DROP TABLE IF EXISTS `students`;
DROP TABLE IF EXISTS `user_roles`;
DROP TABLE IF EXISTS `users`;
DROP TABLE IF EXISTS `roles`;
DROP TABLE IF EXISTS `library_settings`;

-- 1. ROLES TABLE
CREATE TABLE `roles` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `name` ENUM('ROLE_ADMIN', 'ROLE_LIBRARIAN', 'ROLE_STUDENT') NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_roles_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. USERS TABLE
CREATE TABLE `users` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `email` VARCHAR(150) NOT NULL,
    `password_hash` VARCHAR(255) NOT NULL,
    `first_name` VARCHAR(60) NOT NULL,
    `last_name` VARCHAR(60) NOT NULL,
    `phone` VARCHAR(25) DEFAULT NULL,
    `recovery_email` VARCHAR(150) DEFAULT NULL,
    `active` BIT(1) NOT NULL DEFAULT b'1',
    `token_version` BIGINT NOT NULL DEFAULT 1,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_users_email` (`email`),
    KEY `idx_users_phone` (`phone`),
    KEY `idx_users_recovery_email` (`recovery_email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. USER_ROLES JUNCTION TABLE
CREATE TABLE `user_roles` (
    `user_id` BIGINT NOT NULL,
    `role_id` BIGINT NOT NULL,
    PRIMARY KEY (`user_id`, `role_id`),
    KEY `idx_user_roles_role` (`role_id`),
    CONSTRAINT `fk_user_roles_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_user_roles_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. STUDENTS TABLE
CREATE TABLE `students` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `student_code` VARCHAR(30) NOT NULL,
    `phone` VARCHAR(20) DEFAULT NULL,
    `department` VARCHAR(100) DEFAULT NULL,
    `semester` VARCHAR(30) DEFAULT NULL,
    `address` VARCHAR(255) DEFAULT NULL,
    `membership_status` ENUM('ACTIVE', 'EXPIRED', 'PENDING', 'SUSPENDED') NOT NULL DEFAULT 'PENDING',
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_students_code` (`student_code`),
    UNIQUE KEY `uk_students_user_id` (`user_id`),
    CONSTRAINT `fk_student_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. LIBRARIANS TABLE
CREATE TABLE `librarians` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL,
    `employee_code` VARCHAR(30) NOT NULL,
    `phone` VARCHAR(20) DEFAULT NULL,
    `designation` VARCHAR(80) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_librarians_code` (`employee_code`),
    UNIQUE KEY `uk_librarians_user_id` (`user_id`),
    CONSTRAINT `fk_librarian_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. CATEGORIES TABLE
CREATE TABLE `categories` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(100) NOT NULL,
    `description` VARCHAR(255) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_categories_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. BOOKS TABLE
CREATE TABLE `books` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `isbn` VARCHAR(30) NOT NULL,
    `title` VARCHAR(200) NOT NULL,
    `author` VARCHAR(150) NOT NULL,
    `publisher` VARCHAR(150) DEFAULT NULL,
    `publication_year` INT DEFAULT NULL,
    `category_id` BIGINT NOT NULL,
    `quantity` INT NOT NULL,
    `available_quantity` INT NOT NULL,
    `shelf_location` VARCHAR(60) DEFAULT NULL,
    `cover_image_url` VARCHAR(500) DEFAULT NULL,
    `description` VARCHAR(1000) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_books_isbn` (`isbn`),
    KEY `idx_books_title` (`title`),
    KEY `idx_books_author` (`author`),
    KEY `idx_books_category` (`category_id`),
    CONSTRAINT `fk_book_category` FOREIGN KEY (`category_id`) REFERENCES `categories` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. BOOK ISSUES TABLE
CREATE TABLE `book_issues` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `book_id` BIGINT NOT NULL,
    `student_id` BIGINT NOT NULL,
    `issued_by_id` BIGINT DEFAULT NULL,
    `issue_date` DATE DEFAULT NULL,
    `due_date` DATE DEFAULT NULL,
    `reissue_date` DATE DEFAULT NULL,
    `reissue_count` INT NOT NULL DEFAULT 0,
    `status` ENUM('ISSUED', 'OVERDUE', 'REJECTED', 'REQUESTED', 'RETURNED') NOT NULL DEFAULT 'REQUESTED',
    `remarks` VARCHAR(500) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    KEY `idx_issue_book` (`book_id`),
    KEY `idx_issue_student` (`student_id`),
    KEY `idx_issue_due_date` (`due_date`),
    KEY `idx_issue_status` (`status`),
    KEY `fk_issue_librarian` (`issued_by_id`),
    CONSTRAINT `fk_issue_book` FOREIGN KEY (`book_id`) REFERENCES `books` (`id`),
    CONSTRAINT `fk_issue_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
    CONSTRAINT `fk_issue_librarian` FOREIGN KEY (`issued_by_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. BOOK RETURNS TABLE
CREATE TABLE `book_returns` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `book_issue_id` BIGINT NOT NULL,
    `accepted_by_id` BIGINT NOT NULL,
    `return_date` DATE NOT NULL,
    `condition_status` ENUM('DAMAGED', 'GOOD', 'LOST') NOT NULL DEFAULT 'GOOD',
    `late_days` INT NOT NULL,
    `fine_amount` DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    `remarks` VARCHAR(500) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_return_issue` (`book_issue_id`),
    KEY `idx_return_date` (`return_date`),
    KEY `fk_return_user` (`accepted_by_id`),
    CONSTRAINT `fk_return_issue` FOREIGN KEY (`book_issue_id`) REFERENCES `book_issues` (`id`),
    CONSTRAINT `fk_return_user` FOREIGN KEY (`accepted_by_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. FINES TABLE
CREATE TABLE `fines` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `student_id` BIGINT NOT NULL,
    `book_issue_id` BIGINT DEFAULT NULL,
    `fine_type` ENUM('BOOK_DAMAGE', 'BOOK_LOST', 'LATE_RETURN', 'OTHER') NOT NULL,
    `amount` DECIMAL(10, 2) NOT NULL,
    `paid_amount` DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    `status` ENUM('PAID', 'PENDING', 'WAIVED') NOT NULL DEFAULT 'PENDING',
    `description` VARCHAR(500) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    KEY `idx_fines_student` (`student_id`),
    KEY `idx_fines_status` (`status`),
    KEY `fk_fine_issue` (`book_issue_id`),
    CONSTRAINT `fk_fine_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
    CONSTRAINT `fk_fine_issue` FOREIGN KEY (`book_issue_id`) REFERENCES `book_issues` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. PAYMENTS TABLE
CREATE TABLE `payments` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `payment_uuid` VARCHAR(64) NOT NULL,
    `student_id` BIGINT NOT NULL,
    `amount` DECIMAL(10, 2) NOT NULL,
    `payment_type` ENUM('FINE_PAYMENT', 'MEMBERSHIP_FEE', 'OTHER', 'REGISTRATION_FEE') NOT NULL,
    `payment_method` ENUM('CASH', 'GATEWAY_ONLINE', 'UPI') NOT NULL,
    `status` ENUM('FAILED', 'PENDING', 'SUCCESS') NOT NULL DEFAULT 'PENDING',
    `transaction_reference` VARCHAR(100) DEFAULT NULL,
    `gateway_order_id` VARCHAR(100) DEFAULT NULL,
    `gateway_payment_id` VARCHAR(100) DEFAULT NULL,
    `recorded_by_id` BIGINT DEFAULT NULL,
    `remarks` VARCHAR(500) DEFAULT NULL,
    `payment_date` DATETIME(6) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_payments_uuid` (`payment_uuid`),
    KEY `idx_payments_student` (`student_id`),
    KEY `idx_payments_status` (`status`),
    KEY `idx_payments_ref` (`transaction_reference`),
    KEY `fk_payment_recorder` (`recorded_by_id`),
    CONSTRAINT `fk_payment_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
    CONSTRAINT `fk_payment_recorder` FOREIGN KEY (`recorded_by_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. RECEIPTS TABLE
CREATE TABLE `receipts` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `receipt_number` VARCHAR(50) NOT NULL,
    `payment_id` BIGINT NOT NULL,
    `issued_date` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `pdf_storage_path` VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_receipts_number` (`receipt_number`),
    UNIQUE KEY `uk_receipts_payment_id` (`payment_id`),
    CONSTRAINT `fk_receipt_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. PASSWORD RESET TOKENS TABLE
CREATE TABLE `password_reset_tokens` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `token_hash` VARCHAR(120) NOT NULL,
    `user_id` BIGINT NOT NULL,
    `expiry_date` DATETIME(6) NOT NULL,
    `used` BIT(1) NOT NULL DEFAULT b'0',
    `otp_mode` BIT(1) NOT NULL DEFAULT b'0',
    `attempts` INT NOT NULL DEFAULT 0,
    `delivery_channel` VARCHAR(20) DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_reset_token` (`token_hash`),
    KEY `fk_reset_user` (`user_id`),
    CONSTRAINT `fk_reset_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. ACTIVITY LOGS TABLE
CREATE TABLE `activity_logs` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT DEFAULT NULL,
    `action` VARCHAR(100) NOT NULL,
    `module` VARCHAR(50) NOT NULL,
    `ip_address` VARCHAR(50) DEFAULT NULL,
    `details` VARCHAR(1000) DEFAULT NULL,
    `timestamp` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    KEY `idx_activity_user` (`user_id`),
    KEY `idx_activity_timestamp` (`timestamp`),
    CONSTRAINT `fk_activity_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. LIBRARY SETTINGS TABLE
CREATE TABLE `library_settings` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `setting_key` VARCHAR(80) NOT NULL,
    `setting_value` VARCHAR(500) NOT NULL,
    `description` VARCHAR(255) DEFAULT NULL,
    `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `idx_settings_key` (`setting_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. STUDENT ATTENDANCE TABLE
CREATE TABLE `student_attendance` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `student_id` BIGINT NOT NULL,
    `attendance_date` DATE NOT NULL,
    `check_in_time` DATETIME(6) NOT NULL,
    `check_out_time` DATETIME(6) DEFAULT NULL,
    `status` ENUM('COMPLETED', 'PRESENT') NOT NULL DEFAULT 'PRESENT',
    `remarks` VARCHAR(255) DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    KEY `idx_attendance_student_date` (`student_id`, `attendance_date`),
    KEY `idx_attendance_date` (`attendance_date`),
    CONSTRAINT `fk_attendance_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 17. STUDENT STUDY & ASSESSMENT LOGS TABLE
CREATE TABLE `student_study_logs` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `student_id` BIGINT NOT NULL,
    `study_date` DATE NOT NULL,
    `subject_name` VARCHAR(120) NOT NULL,
    `study_hours` DECIMAL(5,2) NOT NULL,
    `homework_assigned` INT NOT NULL DEFAULT 0,
    `homework_completed` INT NOT NULL DEFAULT 0,
    `test_name` VARCHAR(150) DEFAULT NULL,
    `test_marks_obtained` DECIMAL(6,2) DEFAULT NULL,
    `test_max_marks` DECIMAL(6,2) DEFAULT NULL,
    `performance_rating` VARCHAR(40) NOT NULL DEFAULT 'Good',
    `remarks` VARCHAR(500) DEFAULT NULL,
    `recorded_by_user_id` BIGINT DEFAULT NULL,
    `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (`id`),
    KEY `idx_study_logs_student_date` (`student_id`, `study_date`),
    KEY `idx_study_logs_date` (`study_date`),
    CONSTRAINT `fk_study_log_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_study_log_recorder` FOREIGN KEY (`recorded_by_user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
