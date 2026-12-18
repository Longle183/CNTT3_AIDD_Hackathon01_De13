# Đặc tả nghiệp vụ — DeskHub Booking (Đề 13)

## 1. Mục tiêu & Thiết kế API

| Mục | Endpoint | Mô tả |
|---|---|---|
| 4.1 | `GET /api/bookings?status=&zoneType=&q=` | Tìm kiếm tên khách không phân biệt hoa/thường + bỏ khoảng trắng hai đầu; lọc theo `status` và `zoneType` (`OPEN`, `QUIET`, `PRIVATE`). |
| 4.1 | `POST /api/bookings/{id}/check-in` | Check-in đơn `RESERVED` → `ACTIVE`. |
| 4.2 | `POST /api/bookings/{id}/extend` | Gia hạn đơn `RESERVED`/`ACTIVE` thêm `extraDays` (1–10), tính phí bậc thang, ghi lịch sử vào MySQL (`booking_extensions`). |
| 4.2 | `GET /api/bookings/{id}/extensions` | Lấy toàn bộ lịch sử gia hạn của đơn từ MySQL. |
| 4.3 | `POST /api/bookings/{id}/checkout` | Trả chỗ đơn `ACTIVE` → `COMPLETED`, tính phí quá hạn, phí thẻ, hoàn cọc / thu thêm. |
| 4.3 | `GET /api/reports/monthly?month=YYYY-MM` | Báo cáo số đơn `COMPLETED` (theo `checkout_date`) và doanh thu theo 3 nhóm `OPEN`, `QUIET`, `PRIVATE`. |

---

## 2. Chi tiết quy tắc nghiệp vụ & Trường hợp biên

### 2.1. Tìm tên khách, lọc loại khu và Check-in (4.1)
- **Tìm `q`:** `trim()` hai đầu rồi so khớp `contains` không phân biệt hoa/thường (`Locale.ROOT`).
  - *Trường hợp biên:* `q` rỗng `""` hoặc toàn khoảng trắng `"   "` → bỏ qua lọc tên, trả mọi đơn (vẫn áp dụng `status`, `zoneType`).
- **Lọc `zoneType`:** Chỉ chấp nhận `OPEN`, `QUIET`, `PRIVATE`. Giá trị khác (VD `VIP`, `quiet`, `" "`) → `400`.
- **Check-in:**
  - Không tồn tại `id` → `404`.
  - Trạng thái khác `RESERVED` (`ACTIVE`, `COMPLETED`, `CANCELLED`) → `409`.
  - *Trường hợp biên ngày:* `TODAY` phải thuộc `[startDate, endDate]` tính cả hai đầu (`TODAY == startDate` và `TODAY == endDate` đều hợp lệ). `TODAY < startDate` hoặc `TODAY > endDate` → `409`.

### 2.2. Gia hạn chỗ ngồi, tính phí và lịch sử (4.2)
- **`extraDays`:** Phải là JSON integer nguyên từ `1` đến `10`.
  - *Trường hợp biên:* Thiếu body, thiếu `extraDays`, `null`, chuỗi `"5"` / `"abc"`, số thập phân `2.5` / `2.0`, `0`, `-1`, `11` → `400`.
  - Giới hạn 14 ngày chỉ áp dụng khi tạo đơn mới, **không** áp dụng khi gia hạn.
- **Điều kiện đơn:** Không có `id` → `404`; trạng thái `COMPLETED`/`CANCELLED` → `409`; `endDate < TODAY` → `409` (`endDate == TODAY` vẫn gia hạn được); `extensionCount >= 3` → `409`.
- **Hạn mức 20 ngày của khách:** Tổng số ngày của mọi đơn `RESERVED` và `ACTIVE` của cùng khách (với đơn đang gia hạn tính theo `newEndDate = endDate + extraDays`, không đếm trùng đơn đang gia hạn, không cộng `CANCELLED`/`COMPLETED`).
  - *Trường hợp biên:* Tổng `== 20` → hợp lệ; tổng `> 20` → `409`.
- **Phí gia hạn:** 5 ngày đầu `100%` giá ngày của khu, từ ngày thứ 6 trở đi `70%` giá ngày (`Math.round(dailyRate * 0.7)`). Không làm thay đổi `zones.daily_rate`.
- **Lịch sử MySQL (`booking_extensions`):** Lưu `booking_id`, `previous_end_date`, `new_end_date`, `extra_days`, `fee`, `extended_date` (`TODAY`). Response trả về `{ booking, fee, history }`.

### 2.3. Quy tắc tự quyết — Gia hạn khi khu đã hết chỗ (4.3)
- **Câu hỏi:** Khi khách gia hạn một đơn, nếu có ít nhất một ngày trong khoảng ngày thêm (`[oldEndDate + 1, newEndDate]`) mà toàn bộ chỗ ngồi của khu (`seat_count`) đã bị các đơn `RESERVED`/`ACTIVE` khác giữ kín thì hệ thống phải xử lý thế nào?
- **Quyết định:** **Không cho phép gia hạn** — từ chối yêu cầu với mã HTTP `409 Conflict` và thông báo `"The zone has no free seat on at least one day of the extension period"`. Không thay đổi `endDate`, `extensionCount`, `extensionFee` và không ghi dòng lịch sử mới.
- **Lý do:**
  1. Đảm bảo tính nhất quán với quy tắc sức chứa của khu khi tạo đơn (`isZoneFull`): tổng số đơn `RESERVED` + `ACTIVE` trên bất kỳ ngày nào không bao giờ được vượt quá `seat_count` thực tế của khu.
  2. Bảo vệ quyền lợi của khách đã đặt chỗ trước (`RESERVED`) cho các ngày tiếp theo, tránh tình trạng đặt trùng chỗ (overbooking) tại phòng riêng 1 chỗ (`PRIVATE`) hoặc phòng yên tĩnh (`QUIET`).
- **Ca kiểm (với dữ liệu mẫu `init.sql`, `TODAY = 2026-12-15`):**
  - Đơn `#3` (`Pham Gia Huy`, `ACTIVE`, khu `Private Booth 1` có `seat_count = 1`, `2026-12-10` → `2026-12-16`) và đơn `#4` (`Le Thu Ha`, `RESERVED`, cùng khu `Private Booth 1`, `2026-12-18` → `2026-12-22`).
  - Gọi `POST /api/bookings/3/extend` với `{"extraDays": 2}` (ngày thêm: `2026-12-17`, `2026-12-18`).
  - Kết quả mong đợi: `409 Conflict` vì ngày `2026-12-18` đã có đơn `#4` giữ đủ `1/1` chỗ của `Private Booth 1`. (Nếu chỉ gia hạn `{"extraDays": 1}` cho ngày `2026-12-17` thì vẫn còn trống `0/1` chỗ nên được phép `200 OK`).

### 2.4. Trả chỗ, tính tiền cọc và Báo cáo tháng (4.3)
- **Trả chỗ (`POST /api/bookings/{id}/checkout`):**
  - `cardReturned` bắt buộc là JSON boolean (`true`/`false`); thiếu, `null`, chuỗi `"true"`/`"abc"`, số `1` → `400`.
  - Không có `id` → `404`; trạng thái khác `ACTIVE` → `409`.
  - `overstayDays = max(0, TODAY - endDate)`; `overstayFee = dailyRate × min(overstayDays, 3)` (trả sớm → 0 ngày quá hạn, không hoàn tiền ngày chưa ngồi).
  - `cardFee = cardReturned ? 0 : 200_000`.
  - `T = overstayFee + cardFee`: nếu `deposit >= T` thì `refundAmount = deposit - T, extraCharge = 0`; ngược lại `refundAmount = 0, extraCharge = T - deposit`.
  - Cập nhật trạng thái `COMPLETED`, `checkoutDate = TODAY`. Đơn đã `COMPLETED` không check-in/gia hạn/trả chỗ lại được (`409`).
- **Báo cáo tháng (`GET /api/reports/monthly?month=YYYY-MM`):**
  - Thiếu `month`, sai định dạng `YYYY-MM` hoặc tháng không tồn tại (`2026-00`, `2026-13`) → `400`.
  - Chỉ tính các đơn `COMPLETED` có `checkout_date` nằm trong tháng đó (không xét `start_date`/`end_date`).
  - Luôn trả đủ 3 nhóm `OPEN`, `QUIET`, `PRIVATE` (0 nếu không có đơn), tổng số đơn và tổng doanh thu (`bookingFee + extensionFee + overstayFee + cardFee`).

---

## 3. Phạm vi không làm (Out of Scope)
- Không xây dựng hệ thống đăng nhập / phân quyền người dùng.
- Không thêm chức năng huỷ đơn (`CANCELLED`) hay chỉnh sửa/xoá khu ngồi (`zones`).
- Không thay đổi giá ngày (`daily_rate`) hay tiền cọc (`deposit`) của khu.
- Không hoàn tiền những ngày chưa ngồi khi khách trả chỗ trước `endDate`.
- Không sửa tệp `starter-kit/sample-agent.diff`.
