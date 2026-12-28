-- ============================================================================
-- Flyway V3: Book Reissue Tracking & Student Library Attendance (Check-In / Out)
-- ============================================================================

ALTER TABLE `book_issues`
    ADD COLUMN `reissue_date` DATE DEFAULT NULL AFTER `due_date`,
    ADD COLUMN `reissue_count` INT NOT NULL DEFAULT 0 AFTER `reissue_date`;

CREATE TABLE IF NOT EXISTS `student_attendance` (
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
