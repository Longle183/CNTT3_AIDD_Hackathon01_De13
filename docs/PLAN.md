# Kế hoạch thực hiện — DeskHub Booking (Đề 13)

## Bước 1 — Mục 4.1: Sửa tìm tên khách, thêm lọc `zoneType` và Check-in
- **Phạm vi sửa:**
  - Backend: `BookingService.java`, `BookingController.java`.
  - Frontend: `bookingsApi.js`, `App.jsx`.
  - Test: `BookingServiceTest.java`, `BookingControllerTest.java`.
- **Cách kiểm:**
  - Unit test: tìm `bui`, `"  Ly  "`, `"   "`; lọc `zoneType=QUIET&status=ACTIVE`, `zoneType=VIP` → `400`; check-in `#1` → `200`, `#4`/`#21`/`#3` → `409`, `#999` → `404`.
  - Build: `.\gradlew.bat test` và `npm run build`.
  - Chạy thật với MySQL + `curl` kiểm chứng từng ca.

## Bước 2 — Mục 4.2: Gia hạn chỗ ngồi, tính phí bậc thang và lịch sử MySQL
- **Phạm vi sửa:**
  - Backend: thêm `BookingExtension.java`, `BookingExtensionRepository.java`, `ExtendBookingRequest.java`, `ExtendBookingResponse.java`; cập nhật `BookingRepository.java`, `BookingService.java`, `BookingController.java`.
  - Frontend: `bookingsApi.js`, `App.jsx`, `styles.css`.
  - Test: bổ sung test cho `extendBooking` và `getExtensionHistory`.
- **Cách kiểm:**
  - Unit test: kiểm tra đầu vào `extraDays` sai (`null`, `"5"`, `2.5`, `0`, `11`) → `400`; đơn quá hạn / lần 4 / trạng thái `COMPLETED` → `409`; hạn mức 20 ngày (`#1` +5 OK, +6 → `409`; `#11` bỏ qua `#12` đã huỷ); phí 8 ngày (`710.000`) không đổi `zones.daily_rate`; khu hết chỗ (`#3` +2 → `409`).
  - Build: `.\gradlew.bat test` và `npm run build`.
  - Chạy thật với MySQL + `curl`, tải lại trang kiểm tra lịch sử đọc từ MySQL.

## Bước 3 — Mục 4.3: Trả chỗ, tính tiền cọc và Báo cáo tháng theo loại khu
- **Phạm vi sửa:**
  - Backend: thêm `CheckoutBookingRequest.java`, `ZoneTypeReportRow.java`, `MonthlyReportResponse.java`, `ReportController.java`; cập nhật `BookingRepository.java`, `BookingService.java`, `BookingController.java`.
  - Frontend: `bookingsApi.js`, `App.jsx`, `styles.css`.
  - Test: bổ sung test checkout và `ReportControllerTest.java`.
- **Cách kiểm:**
  - Unit test: `cardReturned` sai → `400`; `#5` quá hạn 1 ngày trả thẻ (`refund=100.000`); `#6` quá hạn 5 ngày chạm trần 3 ngày + mất thẻ (`overstay=540.000, card=200.000, extraCharge=240.000`); báo cáo `2026-11` khớp `OPEN 2 / 1.340.000`, `QUIET 1 / 750.000`, `PRIVATE 1 / 2.100.000`, tổng `4 / 4.190.000`; `2026-13` → `400`.
  - Build: `.\gradlew.bat test` và `npm run build`.
  - Chạy thật với MySQL + `curl`.

## Bước 4 — Mục 4.4: Phản biện mã agent (`sample-agent.diff`)
- **Phạm vi sửa:** Chỉ cập nhật mục 5 của `starter-kit/submission.md` (không sửa `sample-agent.diff`).
- **Cách kiểm:** Đối chiếu từng dòng diff với quy tắc 4.1–4.2, xác nhận đủ 3 lỗi (sửa `zone.setDailyRate`, tính đơn `CANCELLED`, đếm trùng đơn đang gia hạn) kèm ví dụ dữ liệu mẫu và cách sửa đúng.

## Bước 5 — Mục 4.5: Bàn giao, bằng chứng chạy thật và kiểm tra Git
- **Phạm vi sửa:** `AGENTS.md`, `docs/SPEC.md`, `docs/PLAN.md`, `starter-kit/submission.md`.
- **Cách kiểm:**
  - Nạp lại `init.sql` vào MySQL, chạy backend và ghi nhận đầu vào/kết quả chạy thật cho toàn bộ ca thành công & ca lỗi của 4.1, 4.2, 4.3.
  - Kiểm tra `git log --oneline`, `git diff --stat <commit-đầu> HEAD`, `git status` sạch và `npm run build` thành công.
