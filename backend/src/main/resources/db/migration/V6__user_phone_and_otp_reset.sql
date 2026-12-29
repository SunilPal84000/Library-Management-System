ALTER TABLE `users`
    ADD COLUMN `phone` VARCHAR(25) DEFAULT NULL AFTER `last_name`,
    ADD COLUMN `recovery_email` VARCHAR(150) DEFAULT NULL AFTER `phone`,
    ADD KEY `idx_users_phone` (`phone`),
    ADD KEY `idx_users_recovery_email` (`recovery_email`);

UPDATE `users` u
JOIN `students` s ON s.user_id = u.id
SET u.phone = s.phone
WHERE u.phone IS NULL AND s.phone IS NOT NULL;

UPDATE `users` u
JOIN `librarians` l ON l.user_id = u.id
SET u.phone = l.phone
WHERE u.phone IS NULL AND l.phone IS NOT NULL;

ALTER TABLE `password_reset_tokens`
    ADD COLUMN `otp_mode` BIT(1) NOT NULL DEFAULT b'0' AFTER `used`,
    ADD COLUMN `attempts` INT NOT NULL DEFAULT 0 AFTER `otp_mode`,
    ADD COLUMN `delivery_channel` VARCHAR(20) DEFAULT NULL AFTER `attempts`;
