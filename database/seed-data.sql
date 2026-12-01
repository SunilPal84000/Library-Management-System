-- ============================================================================
-- ADVANCED LIBRARY MANAGEMENT SYSTEM - INITIAL SEED DATA
-- Valid BCrypt Hashes:
--   Admin     (admin@library.edu)     -> Admin@Library2026!
--   Librarian (librarian@library.edu) -> Librarian@2026!
--   Student   (student@library.edu)   -> Student@2026!
-- ============================================================================

USE `library_management`;

-- 1. Seed Roles
INSERT INTO `roles` (`id`, `name`) VALUES
(1, 'ROLE_ADMIN'),
(2, 'ROLE_LIBRARIAN'),
(3, 'ROLE_STUDENT')
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`);

-- 2. Seed Library Settings
INSERT INTO `library_settings` (`setting_key`, `setting_value`, `description`, `updated_at`) VALUES
('FINE_PER_DAY', '10.00', 'Fine amount in INR per overdue day', NOW(6)),
('DEFAULT_ISSUE_DAYS', '14', 'Standard book loan duration in days', NOW(6)),
('MAX_BOOKS_STUDENT', '4', 'Maximum concurrently issued books per student', NOW(6)),
('LIBRARY_NAME', 'Apex Central Academic Library', 'Official Library Institution Title', NOW(6))
ON DUPLICATE KEY UPDATE `setting_value` = VALUES(`setting_value`), `updated_at` = NOW(6);

-- 3. Seed Book Categories
INSERT INTO `categories` (`id`, `name`, `description`, `created_at`) VALUES
(1, 'Computer Science & Engineering', 'Software Engineering, Cloud, Algorithms, and Artificial Intelligence', NOW(6)),
(2, 'Mathematics & Statistics', 'Calculus, Linear Algebra, Discrete Mathematics, and Optimization', NOW(6)),
(3, 'Business & Management', 'Operations, Finance, Strategic Leadership, and Economics', NOW(6)),
(4, 'Electrical & Electronics', 'Circuits, Microprocessors, Signal Processing, and IoT', NOW(6))
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

-- 4. Seed Sample Books
INSERT INTO `books` (`id`, `isbn`, `title`, `author`, `publisher`, `publication_year`, `category_id`, `quantity`, `available_quantity`, `shelf_location`, `description`, `created_at`) VALUES
(1, '978-0134685991', 'Effective Java (3rd Edition)', 'Joshua Bloch', 'Addison-Wesley', 2018, 1, 5, 5, 'CS-01-A', 'The definitive guide to Java platform best practices.', NOW(6)),
(2, '978-0262033848', 'Introduction to Algorithms (CLRS)', 'Thomas H. Cormen, Charles E. Leiserson', 'MIT Press', 2022, 1, 4, 4, 'CS-02-B', 'Comprehensive algorithmic foundations.', NOW(6)),
(3, '978-0321125217', 'Domain-Driven Design', 'Eric Evans', 'Addison-Wesley', 2003, 1, 3, 3, 'CS-03-C', 'Tackling Complexity in the Heart of Software.', NOW(6)),
(4, '978-0132350884', 'Clean Code: A Handbook of Agile Software Craftsmanship', 'Robert C. Martin', 'Prentice Hall', 2008, 1, 6, 6, 'CS-04-D', 'Writing readable, maintainable, and testable code.', NOW(6)),
(5, '978-0980232776', 'Introduction to Linear Algebra (5th Edition)', 'Gilbert Strang', 'Wellesley-Cambridge Press', 2016, 2, 4, 4, 'MA-01-A', 'Foundational matrix theory, vector spaces, and eigenvalues.', NOW(6))
ON DUPLICATE KEY UPDATE `quantity` = VALUES(`quantity`), `available_quantity` = VALUES(`available_quantity`);

-- 5. Seed Default Admin User (admin@library.edu / Admin@Library2026!)
INSERT INTO `users` (`id`, `email`, `password_hash`, `first_name`, `last_name`, `active`, `created_at`, `updated_at`) VALUES
(1, 'admin@library.edu', '$2a$10$7U4dZeemm1PNJjE8VmWfsOEF5ZD4bFP5Vm4ZguaecvZ1ux6voMYha', 'Chief', 'Administrator', b'1', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE `active` = b'1';

INSERT INTO `user_roles` (`user_id`, `role_id`) VALUES (1, 1)
ON DUPLICATE KEY UPDATE `role_id` = 1;

-- 6. Seed Default Librarian User (librarian@library.edu / Librarian@2026!)
INSERT INTO `users` (`id`, `email`, `password_hash`, `first_name`, `last_name`, `active`, `created_at`, `updated_at`) VALUES
(2, 'librarian@library.edu', '$2a$10$HLBN1SoLTdltV5ayFpx5BeJTMIbxOBkZ8Qya1EDQc8zDASOcYdSHS', 'Head', 'Librarian', b'1', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE `active` = b'1';

INSERT INTO `user_roles` (`user_id`, `role_id`) VALUES (2, 2)
ON DUPLICATE KEY UPDATE `role_id` = 2;

INSERT INTO `librarians` (`id`, `user_id`, `employee_code`, `phone`, `designation`, `created_at`) VALUES
(1, 2, 'LIB-0001', '+91 9876543210', 'Head of Acquisitions', NOW(6))
ON DUPLICATE KEY UPDATE `designation` = VALUES(`designation`);

-- 7. Seed Sample Student User (student@library.edu / Student@2026!)
INSERT INTO `users` (`id`, `email`, `password_hash`, `first_name`, `last_name`, `active`, `created_at`, `updated_at`) VALUES
(3, 'student@library.edu', '$2a$10$Ig8rX2DLDBQaUtk0zD5yT.xxV3iKlfQ4ti5HZtLaa9dTxPNuEkCpa', 'Aarav', 'Verma', b'1', NOW(6), NOW(6))
ON DUPLICATE KEY UPDATE `active` = b'1';

INSERT INTO `user_roles` (`user_id`, `role_id`) VALUES (3, 3)
ON DUPLICATE KEY UPDATE `role_id` = 3;

INSERT INTO `students` (`id`, `user_id`, `student_code`, `phone`, `department`, `semester`, `address`, `membership_status`, `created_at`) VALUES
(1, 3, 'STU20260001', '+91 9811223344', 'Computer Science', '4th Semester', 'Campus Hostel Block A, Room 108', 'ACTIVE', NOW(6))
ON DUPLICATE KEY UPDATE `membership_status` = VALUES(`membership_status`);
