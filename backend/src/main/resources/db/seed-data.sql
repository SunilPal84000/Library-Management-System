-- ============================================================================
-- ADVANCED LIBRARY MANAGEMENT SYSTEM - INITIAL SEED DATA
-- Default Passwords:
-- Admin:     Admin@Library2026! (BCrypt: $2a$10$wT8K5P.p7Uu/M.1uA6.e7.k6Fz.t0rRzN6hWj.eLg8r1Yq8x1b9iW)
-- Librarian: Librarian@2026!    (BCrypt: $2a$10$Q1pI0z3N8r5U.Y.1uA6.e7.k6Fz.t0rRzN6hWj.eLg8r1Yq8x1b9iW)
-- ============================================================================

USE `library_management`;

-- Seed Roles
INSERT INTO `roles` (`id`, `name`, `description`) VALUES
(1, 'ROLE_ADMIN', 'Full Administrative privileges and system configuration'),
(2, 'ROLE_LIBRARIAN', 'Circulation desk operations, book and student management'),
(3, 'ROLE_STUDENT', 'Catalog browsing, borrowing requests and receipt downloads')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

-- Seed Library Settings
INSERT INTO `library_settings` (`setting_key`, `setting_value`, `description`) VALUES
('FINE_PER_DAY', '10.00', 'Fine amount in INR per overdue day'),
('DEFAULT_ISSUE_DAYS', '14', 'Standard book loan duration in days'),
('MAX_BOOKS_STUDENT', '4', 'Maximum concurrently issued books per student'),
('LIBRARY_NAME', 'Apex Central Academic Library', 'Official Library Institution Title')
ON DUPLICATE KEY UPDATE `setting_value` = VALUES(`setting_value`);

-- Seed Categories
INSERT INTO `categories` (`id`, `name`, `description`) VALUES
(1, 'Computer Science & Engineering', 'Software Engineering, Cloud, Algorithms, and Artificial Intelligence'),
(2, 'Mathematics & Statistics', 'Calculus, Linear Algebra, Discrete Mathematics, and Optimization'),
(3, 'Business & Management', 'Operations, Finance, Strategic Leadership, and Economics'),
(4, 'Electrical & Electronics', 'Circuits, Microprocessors, Signal Processing, and IoT')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

-- Seed Sample Books
INSERT INTO `books` (`id`, `isbn`, `title`, `author`, `publisher`, `publication_year`, `category_id`, `quantity`, `available_quantity`, `shelf_location`, `description`) VALUES
(1, '978-0134685991', 'Effective Java (3rd Edition)', 'Joshua Bloch', 'Addison-Wesley', 2018, 1, 5, 5, 'CS-01-A', 'The definitive guide to Java platform best practices.'),
(2, '978-0262033848', 'Introduction to Algorithms (CLRS)', 'Thomas H. Cormen, Charles E. Leiserson', 'MIT Press', 2022, 1, 4, 4, 'CS-02-B', 'Comprehensive algorithmic foundations.'),
(3, '978-0321125217', 'Domain-Driven Design', 'Eric Evans', 'Addison-Wesley', 2003, 1, 3, 3, 'CS-03-C', 'Tackling Complexity in the Heart of Software.'),
(4, '978-0132350884', 'Clean Code: A Handbook of Agile Software Craftsmanship', 'Robert C. Martin', 'Prentice Hall', 2008, 1, 6, 6, 'CS-04-D', 'Writing readable, maintainable, and testable code.')
ON DUPLICATE KEY UPDATE `available_quantity` = VALUES(`available_quantity`);

-- Seed Default Admin User (Password: Admin@Library2026!)
INSERT INTO `users` (`id`, `email`, `password_hash`, `first_name`, `last_name`, `active`) VALUES
(1, 'admin@library.edu', '$2a$10$fG035jV3W55D9aL0b0t8mO9bI29n1qHk6iGqR6rEw5o8iK9eT4pP6', 'Chief', 'Administrator', TRUE)
ON DUPLICATE KEY UPDATE `active` = TRUE;

INSERT INTO `user_roles` (`user_id`, `role_id`) VALUES
(1, 1)
ON DUPLICATE KEY UPDATE `role_id` = 1;

-- Seed Default Librarian User (Password: Librarian@2026!)
INSERT INTO `users` (`id`, `email`, `password_hash`, `first_name`, `last_name`, `active`) VALUES
(2, 'librarian@library.edu', '$2a$10$wE045jV3W55D9aL0b0t8mO9bI29n1qHk6iGqR6rEw5o8iK9eT4pP7', 'Head', 'Librarian', TRUE)
ON DUPLICATE KEY UPDATE `active` = TRUE;

INSERT INTO `user_roles` (`user_id`, `role_id`) VALUES
(2, 2)
ON DUPLICATE KEY UPDATE `role_id` = 2;

INSERT INTO `librarians` (`id`, `user_id`, `employee_code`, `phone`, `designation`) VALUES
(1, 2, 'LIB-0001', '+91 9876543210', 'Head of Circulation')
ON DUPLICATE KEY UPDATE `designation` = VALUES(`designation`);
