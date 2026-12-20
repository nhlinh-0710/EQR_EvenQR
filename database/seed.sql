-- =========================================================
-- EventQR Sample Seed Data (Idempotent — safe to re-run)
-- =========================================================
-- Local demo accounts (BCrypt $2a$10$ hash for plaintext: password):
--   1. Organizer : organizer@eventqr.vn / password
--   2. Attendee  : user@eventqr.vn      / password
--   3. Admin     : admin@eventqr.com    / password
-- NOTE: For local development and demo only. Never use in production.
-- =========================================================

SET NAMES utf8mb4;
USE `even_qr`;

START TRANSACTION;

-- 1. Sample Accounts
INSERT IGNORE INTO `account`
  (`user_id`, `name`, `email`, `password_hash`, `phone`, `role`, `is_active`)
VALUES
  (1, 'Ban Tổ Chức DTU Tech', 'organizer@eventqr.vn', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', '0905111222', 'organizer', 1),
  (2, 'Nguyễn Minh Khôi',     'user@eventqr.vn',      '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', '0905333444', 'user',      1),
  (3, 'Quản Trị Viên EventQR','admin@eventqr.com',    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', '0905000999', 'admin',     1);

-- 2. Sample Events (Upcoming, Ongoing, Completed)
INSERT IGNORE INTO `event`
  (`event_id`, `title`, `description`, `category`, `location`, `start_time`, `end_time`, `status`, `max_participants`, `organizer_id`, `image_url`)
VALUES
  (
    1,
    'Workshop Kiến Trúc Microservices & Spring Boot 2026',
    'Chia sẻ thực chiến xây dựng hệ thống backend chịu tải cao với Spring Boot 3, Docker và MySQL dành cho sinh viên CNTT tại Đà Nẵng.',
    'workshop',
    'Hội trường F, 03 Quang Trung, Đà Nẵng',
    DATE_ADD(NOW(), INTERVAL 7 DAY),
    DATE_ADD(DATE_ADD(NOW(), INTERVAL 7 DAY), INTERVAL 3 HOUR),
    'UPCOMING',
    150,
    1,
    NULL
  ),
  (
    2,
    'Tech Meetup Đà Nẵng: AI Ứng Dụng Trong Sản Phẩm Thực Tế',
    'Buổi giao lưu trực tiếp giữa kỹ sư phần mềm và diễn giả về tích hợp LLM, bảo mật API và tối ưu hiệu năng sản phẩm.',
    'meetup',
    'Tầng 5, Tòa nhà DTU Innovation, 254 Nguyễn Văn Linh, Đà Nẵng',
    DATE_SUB(NOW(), INTERVAL 1 HOUR),
    DATE_ADD(NOW(), INTERVAL 3 HOUR),
    'ONGOING',
    80,
    1,
    NULL
  ),
  (
    3,
    'Hội Thảo Khởi Nghiệp Công Nghệ Miền Trung',
    'Tổng kết xu hướng khởi nghiệp công nghệ, gọi vốn hạt giống và trải nghiệm check-in sự kiện thông minh bằng mã QR.',
    'seminar',
    'Trung tâm Hội nghị Đà Nẵng, 120 Phan Châu Trinh, Đà Nẵng',
    DATE_SUB(NOW(), INTERVAL 3 DAY),
    DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 3 HOUR),
    'COMPLETED',
    200,
    1,
    NULL
  );

-- 3. Sample Tickets
INSERT IGNORE INTO `event_ticket`
  (`ticket_id`, `event_id`, `user_id`, `name`, `email`, `phone`, `occupation`, `ticket_type`, `note`, `registered_at`, `cancelled`)
VALUES
  (1, 1, 2, 'Nguyễn Minh Khôi', 'user@eventqr.vn', '0905333444', 'Sinh viên CNTT', 'REGULAR', 'Rất mong được học thêm về Spring Security', NOW(), 0),
  (2, 2, 2, 'Nguyễn Minh Khôi', 'user@eventqr.vn', '0905333444', 'Sinh viên CNTT', 'VIP',     'Tham dự phiên hỏi đáp trực tiếp',           DATE_SUB(NOW(), INTERVAL 1 DAY), 0),
  (3, 3, 2, 'Nguyễn Minh Khôi', 'user@eventqr.vn', '0905333444', 'Sinh viên CNTT', 'REGULAR', 'Đã tham dự đầy đủ',                         DATE_SUB(NOW(), INTERVAL 5 DAY), 0);

-- 4. Sample Check-in History (for completed event #3)
INSERT IGNORE INTO `checkin_history`
  (`id`, `ticket_id`, `user_id`, `event_id`, `checkin_time`)
VALUES
  (1, 3, 2, 3, DATE_SUB(NOW(), INTERVAL 3 DAY));

-- 5. Sample Feedback (for completed event #3, with organizer reply)
INSERT IGNORE INTO `feedbacks`
  (`feedback_id`, `event_id`, `user_id`, `rating`, `comment`, `organizer_reply`, `organizer_reply_at`, `created_at`)
VALUES
  (
    1,
    3,
    2,
    5,
    'Sự kiện tổ chức rất chuyên nghiệp, quy trình quét mã QR check-in nhanh gọn chỉ mất vài giây!',
    'Cảm ơn bạn Minh Khôi đã tham dự và ủng hộ! Hẹn gặp lại bạn ở Workshop Spring Boot sắp tới.',
    DATE_SUB(NOW(), INTERVAL 2 DAY),
    DATE_SUB(NOW(), INTERVAL 2 DAY)
  );

-- 6. Sample Notification
INSERT IGNORE INTO `notifications`
  (`notification_id`, `user_id`, `event_id`, `title`, `message`, `status`, `created_at`)
VALUES
  (
    1,
    2,
    1,
    'Đăng ký sự kiện thành công',
    'Bạn đã đăng ký thành công sự kiện "Workshop Kiến Trúc Microservices & Spring Boot 2026". Hãy lưu mã QR để check-in nhanh chóng.',
    'unread',
    NOW()
  );

COMMIT;
