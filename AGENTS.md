# AGENTS.md — Quy ước dự án DeskHub Booking

## 1. Tổng quan & Công nghệ
- **Backend:** Java 17, Spring Boot 3.3.5, Spring Data JPA, Gradle (`starter-kit/deskhub-booking/backend/`).
- **Database:** MySQL 8 (`deskhub_db`), cấu hình qua `starter-kit/deskhub-booking/.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DESKHUB_TODAY`). Hibernate dùng `spring.jpa.hibernate.ddl-auto=update`.
- **Frontend:** React 18 + Vite (`starter-kit/deskhub-booking/frontend/`), gọi backend qua proxy `/api`.

## 2. Quy ước mã nguồn & Kiến trúc
- **Phân lớp Backend:** `controller/` chỉ nhận request và gọi `service/`; toàn bộ quy tắc nghiệp vụ và kiểm tra hợp lệ nằm ở `BookingService`; truy vấn CSDL ở `repository/`; lỗi trả qua `ApiException(HttpStatus, message)` được `GlobalExceptionHandler` chuyển thành JSON `{"error": "..."}`.
- **Không viết cứng dữ liệu mẫu:** Không hardcode `id`, `customerName`, `dailyRate`, `deposit`, hay ngày hệ thống (`TODAY` luôn đọc từ `BookingService.getToday()` cấu hình qua `DESKHUB_TODAY`).
- **Kiểm tra dữ liệu đầu vào nghiêm ngặt:**
  - Các trường số nguyên (`extraDays`) và boolean (`cardReturned`) dùng `JsonNode` để tránh Jackson tự ép kiểu (`"5"` → `5`, `2.5` → `2`, `"true"` → `true`).
  - Trả về đúng mã HTTP: `400 Bad Request` (sai tham số/kiểu/định dạng), `404 Not Found` (không có mã đơn), `409 Conflict` (sai trạng thái hoặc vi phạm quy tắc nghiệp vụ).
- **Toàn vẹn dữ liệu:**
  - Không bao giờ sửa `Zone.dailyRate` khi tính phí gia hạn hay phí quá hạn.
  - Mọi thao tác ghi nhiều bảng (`extendBooking`) phải đặt trong `@Transactional`.
  - Lịch sử gia hạn phải lưu vào MySQL (`booking_extensions`) để tải lại trang vẫn còn.

## 3. Phạm vi không được sửa
- **Không sửa** `starter-kit/sample-agent.diff` (tệp đề bài dùng cho mục 4.4).
- **Không sửa** schema sẵn có của `zones` và `bookings` trong `database/init.sql` (giảng viên chạy trên bộ dữ liệu khác cùng cấu trúc bảng).
- **Không phá vỡ** các chức năng sẵn có: `GET /api/health`, `GET /api/zones`, `GET /api/bookings`, `POST /api/bookings`.
- **Không commit** các tệp/thư mục bỏ qua: `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.

## 4. Quy trình kiểm chứng trước khi commit
1. Chạy unit test backend: `.\gradlew.bat test` (từ `backend/`) — bắt buộc `BUILD SUCCESSFUL`.
2. Build production frontend: `npm run build` (từ `frontend/`) — bắt buộc không có lỗi.
3. Kiểm tra `git status` sạch, chỉ chứa tệp trong phạm vi nhiệm vụ.
4. Commit theo từng mốc tính năng (4.1, 4.2, 4.3, 4.4, 4.5) với thông điệp rõ ràng.
