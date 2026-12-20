-- =========================================================
-- EventQR Database Schema (MySQL 8.0+)
-- =========================================================
SET NAMES utf8mb4;
SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";

CREATE DATABASE IF NOT EXISTS `even_qr`
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `even_qr`;

-- 1. Account
CREATE TABLE IF NOT EXISTS `account` (
  `user_id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `email` VARCHAR(150) NOT NULL,
  `password_hash` VARCHAR(255) NOT NULL,
  `phone` VARCHAR(20) DEFAULT NULL,
  `role` ENUM('user','organizer','admin') NOT NULL DEFAULT 'user',
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_account_email` (`email`),
  KEY `idx_account_role` (`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Event
CREATE TABLE IF NOT EXISTS `event` (
  `event_id` BIGINT NOT NULL AUTO_INCREMENT,
  `title` VARCHAR(255) NOT NULL,
  `description` TEXT,
  `category` VARCHAR(100) DEFAULT NULL,
  `location` VARCHAR(255) DEFAULT NULL,
  `start_time` DATETIME(6) DEFAULT NULL,
  `end_time` DATETIME(6) DEFAULT NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
  `max_participants` INT DEFAULT NULL,
  `organizer_id` BIGINT NOT NULL,
  `image_url` VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`event_id`),
  KEY `idx_event_organizer_created` (`organizer_id`, `created_at`),
  KEY `idx_event_status_time` (`status`, `start_time`, `end_time`),
  KEY `idx_event_category` (`category`),
  CONSTRAINT `chk_event_max_participants`
      CHECK (`max_participants` IS NULL OR `max_participants` > 0),
  CONSTRAINT `fk_event_organizer`
      FOREIGN KEY (`organizer_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Event Ticket
CREATE TABLE IF NOT EXISTS `event_ticket` (
  `ticket_id` BIGINT NOT NULL AUTO_INCREMENT,
  `event_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `email` VARCHAR(150) NOT NULL,
  `phone` VARCHAR(20) DEFAULT NULL,
  `occupation` VARCHAR(100) DEFAULT NULL,
  `ticket_type` VARCHAR(50) NOT NULL DEFAULT 'REGULAR',
  `note` TEXT,
  `registered_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `cancelled` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`ticket_id`),
  UNIQUE KEY `uk_ticket_event_user` (`event_id`, `user_id`),
  KEY `idx_ticket_event_cancelled` (`event_id`, `cancelled`),
  KEY `idx_ticket_user` (`user_id`),
  CONSTRAINT `fk_ticket_event`
      FOREIGN KEY (`event_id`) REFERENCES `event` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ticket_user`
      FOREIGN KEY (`user_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Check-in History
CREATE TABLE IF NOT EXISTS `checkin_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `event_id` BIGINT NOT NULL,
  `checkin_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_checkin_ticket` (`ticket_id`),
  KEY `idx_checkin_event_user` (`event_id`, `user_id`),
  KEY `idx_checkin_user` (`user_id`),
  KEY `idx_checkin_time` (`checkin_time`),
  CONSTRAINT `fk_checkin_ticket`
      FOREIGN KEY (`ticket_id`) REFERENCES `event_ticket` (`ticket_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_checkin_event`
      FOREIGN KEY (`event_id`) REFERENCES `event` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_checkin_user`
      FOREIGN KEY (`user_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Feedbacks
CREATE TABLE IF NOT EXISTS `feedbacks` (
  `feedback_id` BIGINT NOT NULL AUTO_INCREMENT,
  `event_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `rating` TINYINT NOT NULL CHECK (`rating` BETWEEN 1 AND 5),
  `comment` TEXT,
  `organizer_reply` TEXT DEFAULT NULL,
  `organizer_reply_at` DATETIME(6) DEFAULT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`feedback_id`),
  UNIQUE KEY `uniq_event_user_feedback` (`event_id`, `user_id`),
  KEY `idx_fb_event_created` (`event_id`, `created_at`),
  KEY `idx_fb_user_created` (`user_id`, `created_at`),
  CONSTRAINT `fk_feedbacks_event`
      FOREIGN KEY (`event_id`) REFERENCES `event` (`event_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_feedbacks_user`
      FOREIGN KEY (`user_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Notifications
CREATE TABLE IF NOT EXISTS `notifications` (
  `notification_id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `event_id` BIGINT DEFAULT NULL,
  `title` VARCHAR(200) DEFAULT NULL,
  `message` TEXT NOT NULL,
  `status` ENUM('unread','read') NOT NULL DEFAULT 'unread',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`notification_id`),
  KEY `idx_notif_user_status` (`user_id`, `status`),
  KEY `idx_notif_user_created` (`user_id`, `created_at`),
  KEY `idx_notif_dedup` (`user_id`, `event_id`, `title`),
  KEY `idx_notif_event` (`event_id`),
  CONSTRAINT `fk_notifications_user`
      FOREIGN KEY (`user_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_notifications_event`
      FOREIGN KEY (`event_id`) REFERENCES `event` (`event_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Chat Logs
CREATE TABLE IF NOT EXISTS `chat_logs` (
  `chat_id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `message` TEXT NOT NULL,
  `sender` ENUM('user','bot') NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`chat_id`),
  KEY `idx_chat_user` (`user_id`),
  CONSTRAINT `fk_chat_logs_user`
      FOREIGN KEY (`user_id`) REFERENCES `account` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

COMMIT;
