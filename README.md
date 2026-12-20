# EventQR v2.0 — Hệ Thống Quản Lý Sự Kiện & Vé Điện Tử QR Ký Số

**EventQR** là nền tảng quản lý sự kiện full-stack được xây dựng với **Spring Boot 3.2 (Java 17)**, **MySQL 8.0** và **Modular Vanilla ES6+**, hỗ trợ xác thực **JWT Stateless**, phát hành vé QR ký số **HMAC-SHA256** chống giả mạo, thông báo thời gian thực qua **WebSocket (STOMP)** và trợ lý ảo **AI Chatbot**.

---

## Kiến Trúc & Điểm Nổi Bật

### Bảo Mật & Logic Nghiệp Vụ
- **Xác thực & Phân quyền JWT (`Spring Security` + `JJWT`)**: Phiên làm việc Stateless với `JwtAuthenticationFilter`, bảo vệ quyền sở hữu tài nguyên theo vai trò (`user`, `organizer`, `admin`) và chống leo thang đặc quyền (Mass Assignment).
- **Vé Điện Tử QR Ký Số (`HMAC-SHA256`)**: Mỗi vé phát hành đi kèm `qrToken` (Base64 JSON có chữ ký `sig`) và mã định danh `#<ticketId>-E<eventId>-U<userId>-<HMAC>`, ngăn chặn làm giả mã QR, chặn check-in vé đã hủy hoặc quét chéo sự kiện của Ban tổ chức khác.
- **Kiểm Soát Sức Chứa & Trạng Thái Sự Kiện**: Tự động kiểm tra giới hạn `maxParticipants`, trạng thái mở đăng ký (`UPCOMING`/`ONGOING`) và hỗ trợ đăng ký lại hợp lệ sau khi hủy vé.
- **Tối Ưu Hóa Truy Vấn Database**: Truy vấn gộp theo lô (`IN (...)` batch loading) loại bỏ triệt để lỗi N+1 Query ở các luồng Thống kê, Dashboard, Lịch sử Check-in, Danh sách Người tham dự và Feedback.
- **Lưu Trữ Ảnh & Xuất Báo Cáo Chuẩn Hóa**: Lưu đường dẫn ảnh tương đối đa nền tảng (`/images/events/...`), xuất danh sách người tham dự ra CSV và xuất báo cáo đánh giá ra PDF hỗ trợ font tiếng Việt Unicode (`IDENTITY_H`).

### Frontend Modular & Design System (`ui-ux-pro-max`)
- **Design System Chuẩn Hóa (`design-system/eventqr/MASTER.md` + `frontend/css/design-system.css`)**: Hệ thống token tập trung (`--eqr-*`, palette Cobalt/Slate tương phản chuẩn WCAG 2.2 AA, typography `Plus Jakarta Sans` + `Fira Code` với `tabular-nums`, focus ring bàn phím rõ ràng, hỗ trợ `prefers-reduced-motion`).
- **App Shell Dùng Chung (`frontend/css/layout.css` + `frontend/js/core/ui-shell.js`)**: Tách biệt hoàn toàn lớp layout dùng chung cho cả Ban tổ chức (`pages/admin/*`) và Người tham dự (`pages/user/*`), loại bỏ CSS dư thừa và xung đột token.
- **Core Client Tập Trung (`js/core/api.js`)**: Tự động đính kèm `Authorization: Bearer <token>`, xử lý lỗi HTTP/401 thống nhất, chuẩn hóa URL ảnh và chống XSS (`escapeHtml`).

---

## Cấu Trúc Thư Mục

```text
EventQR/
├── backend/                              # Spring Boot 3.2 REST API & WebSocket Server
│   ├── src/main/java/com/eventqr/
│   │   ├── config/                       # SecurityConfig, WebConfig, WebSocketConfig
│   │   ├── controller/                   # REST Controllers (Auth, Event, CheckIn, Attendee, ...)
│   │   ├── dto/                          # Request / Response DTOs + Bean Validation
│   │   ├── exception/                    # Custom Exceptions & GlobalExceptionHandler
│   │   ├── model/                        # JPA Entities (Account, Event, EventTicket, ...)
│   │   ├── repository/                   # Spring Data JPA Repositories
│   │   ├── security/                     # JwtService, JwtAuthenticationFilter, SecurityUtils
│   │   ├── service/                      # Business Logic & PDF Export Services
│   │   └── util/                         # QrSignatureUtil, ImageUrlConverter
│   ├── src/test/java/com/eventqr/        # JUnit 5 + Mockito Unit Test Suite
│   └── pom.xml                           # Maven Build & JaCoCo Coverage Config
│
├── frontend/                             # Web Client Application
│   ├── index.html                        # Landing Page & Auth Modals
│   ├── css/                              # Design System & Page Stylesheets
│   ├── js/
│   │   ├── core/                         # api.js, auth.js, notifications.js, websocket.js, chatbot.js
│   │   ├── admin/                        # Organizer Modules (dashboard, events, create-event, qr-checkin, ...)
│   │   └── user/                         # Attendee Modules (suggest-events, my-tickets, feedback, profile)
│   └── pages/
│       ├── admin/                        # Giao diện dành cho Ban tổ chức
│       └── user/                         # Giao diện dành cho Người tham dự
│
├── database/
│   ├── even_qr.sql                       # MySQL 8.0 Schema (UTF-8 Unicode, Indexes & Constraints)
│   └── seed.sql                          # Dữ liệu mẫu idempotent cho môi trường dev/demo
├── design-system/
│   └── eventqr/MASTER.md                 # Nguồn chuẩn Design System (ui-ux-pro-max)
├── docker-compose.yml                    # Khởi chạy nhanh MySQL 8.0 kèm tự động nạp schema
└── tests/
    ├── verification/                     # Bộ test tự động không phụ thuộc ngoài (Node.js)
    ├── api/                              # Playwright API Test Specs
    └── ui/                               # Playwright UI E2E Test Specs
```

---

## Hướng Dẫn Cài Đặt & Chạy Dự Án

### 1. Yêu Cầu Môi Trường
- **JDK** 17+ (tương thích tốt với JDK 17 / 21)
- **Maven** 3.8+
- **MySQL** 8.0+
- **Node.js** 18+ (tùy chọn, dùng cho dev server và E2E tests)

### 2. Khởi Tạo Cơ Sở Dữ Liệu
Khởi chạy nhanh bằng Docker Compose (tự động nạp `database/even_qr.sql`):
```bash
docker compose up -d
```
Hoặc nạp thủ công vào MySQL local (kèm dữ liệu mẫu tùy chọn):
```bash
mysql -u root -p < database/even_qr.sql
mysql -u root -p < database/seed.sql
```

### 3. Chạy Toàn Bộ Dự Án Chỉ Với 1 Lệnh
Từ thư mục gốc của dự án, chạy lệnh duy nhất sau (tự động giải phóng cổng cũ nếu kẹt, tự tạo `application.properties` từ file mẫu nếu chưa có, khởi chạy đồng thời **Frontend** ở cổng `5500` và **Spring Boot Backend** ở cổng `8080`, kiểm tra health-check và mở trình duyệt):

```bash
npm run dev
```

*(Trên Windows cũng có thể nhấp đúp trực tiếp vào file `START_ALL.bat`).*
Nhấn `Ctrl + C` để tắt sạch đồng thời cả tiến trình Frontend lẫn cây tiến trình Java/Maven của Backend.

Nếu muốn chạy riêng từng phần:
- Chỉ chạy Frontend (`http://localhost:5500`): `npm run start:frontend`
- Chỉ chạy Backend (`http://localhost:8080`): `npm run start:backend`

---

## Các Endpoint REST API Chính

| Phân hệ | Method & Endpoint | Mô tả |
| :--- | :--- | :--- |
| **Auth & Hồ sơ** | `POST /api/auth/register` | Đăng ký tài khoản (`user` / `organizer`) & cấp JWT |
| | `POST /api/auth/login` | Đăng nhập & nhận JWT Bearer token |
| | `GET /api/auth/me` | Lấy thông tin tài khoản từ JWT hiện tại |
| | `PUT /api/auth/profile/{userId}` | Cập nhật họ tên, số điện thoại và đổi mật khẩu |
| **Sự kiện** | `GET /api/events` | Danh sách sự kiện công khai |
| | `GET /api/events/my-events` | Danh sách sự kiện của Ban tổ chức |
| | `POST /api/events` | Tạo sự kiện mới (hỗ trợ `multipart/form-data`) |
| | `PUT /api/events/{id}` | Cập nhật thông tin / trạng thái sự kiện |
| | `DELETE /api/admin/events/{eventId}` | Xóa sự kiện và toàn bộ dữ liệu liên quan |
| **Vé & Tham dự** | `POST /api/events/register` | Đăng ký tham gia sự kiện (kiểm tra sức chứa) |
| | `GET /api/user/{userId}/tickets` | Danh sách vé của người dùng (kèm `qrToken` ký số) |
| | `DELETE /api/user/{userId}/tickets/{ticketId}` | Hủy vé đã đăng ký (trước khi check-in) |
| | `GET /api/events/{eventId}/attendees` | Danh sách người tham dự của sự kiện (Organizer) |
| **QR Check-in** | `POST /api/checkin` | Quét check-in bằng payload QR Base64 ký số HMAC |
| | `POST /api/checkin-by-code` | Check-in thủ công bằng mã định danh vé |
| | `GET /api/checkin-history` | Lịch sử check-in theo Ban tổ chức / Sự kiện |
| **Thống kê & Đánh giá** | `GET /api/dashboard/statistics` | Chỉ số tổng quan Dashboard |
| | `GET /api/statistics/organizer/{organizerId}` | Thống kê chuỗi thời gian & theo từng sự kiện |
| | `POST /api/feedback` | Gửi đánh giá sự kiện đã kết thúc (1–5 sao) |
| | `POST /api/feedback/{feedbackId}/reply` | Ban tổ chức phản hồi đánh giá |
| | `GET /api/feedback/admin/event/{eventId}/export-pdf` | Xuất báo cáo đánh giá định dạng PDF Unicode |
| **Thông báo** | `GET /api/notifications/user/{userId}` | Danh sách thông báo của người dùng |
| | `PUT /api/notifications/user/{userId}/read-all` | Đánh dấu đã đọc toàn bộ thông báo |

---

## Kiểm Thử & Chất Lượng Mã Nguồn

1. Chạy bộ kiểm chứng tự động kiến trúc, bảo mật, Design System, HTML/JS & Database schema (không cần cài thêm package):
```bash
npm run verify
```

2. Chạy toàn bộ bộ kiểm thử đơn vị Backend (JUnit 5 + Mockito) và xuất báo cáo độ phủ mã nguồn **JaCoCo**:
```bash
mvn -f backend/pom.xml clean verify
```
Báo cáo HTML được sinh tại `backend/target/site/jacoco/index.html`.
