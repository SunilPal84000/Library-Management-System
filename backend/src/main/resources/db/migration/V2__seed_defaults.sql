-- ============================================================================
-- Flyway V2: Core Security Roles & Default Library Settings (Idempotent)
-- ============================================================================

INSERT IGNORE INTO `roles` (`name`) VALUES
('ROLE_ADMIN'),
('ROLE_LIBRARIAN'),
('ROLE_STUDENT');

INSERT IGNORE INTO `library_settings` (`setting_key`, `setting_value`, `description`, `updated_at`) VALUES
('FINE_PER_DAY', '10.00', 'Fine amount in INR per overdue day', NOW(6)),
('DEFAULT_ISSUE_DAYS', '14', 'Standard book loan duration in days', NOW(6)),
('MAX_BOOKS_STUDENT', '4', 'Maximum concurrently issued books per student', NOW(6)),
('LIBRARY_NAME', 'Apex Central Academic Library', 'Official Library Institution Title', NOW(6));
