# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** (Windows / macOS)
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
(Ghi tại đây)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.calculateExtensionFee` (dòng 216): `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` sửa trực tiếp thuộc tính `dailyRate` trên JPA entity `Zone` đang nằm trong `@Transactional`. | Hibernate tự động lưu giá ngày đã giảm 30% xuống bảng `zones` trong MySQL, vi phạm quy tắc "gia hạn không được làm thay đổi giá ngày của khu". VD: gia hạn đơn `#10` (khu `Open Hall B`, giá `100.000/ngày`) thêm `8` ngày → giá ngày của `Open Hall B` bị đổi thành `70.000/ngày`; mọi đơn mới tạo ở `Open Hall B`, các lần gia hạn sau hoặc phí quá hạn đơn `#5` sẽ bị tính sai theo `70.000/ngày`. | Không gọi `zone.setDailyRate(...)`; dùng biến cục bộ `int discountedRate = (int) Math.round(zone.getDailyRate() * 0.7);` rồi cộng `discountedRate * (extraDays - FULL_PRICE_EXTRA_DAYS)` vào `fee`. |
| 2 | `BookingRepository` (dòng 141) và `BookingService.heldDaysOfOtherBookings` (dòng 298): `findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` chỉ loại đơn `COMPLETED` nên vẫn cộng cả đơn `CANCELLED` vào hạn mức 20 ngày. | Các đơn đã huỷ bị tính vào tổng số ngày của khách, gây từ chối gia hạn oan (`409 Conflict`). VD: `Ly Hoang Yen` có `#11` (`RESERVED`, 4 ngày) và `#12` (`CANCELLED`, 12 ngày); khi gia hạn `#11` thêm `8` ngày, tổng hợp lệ là `4 + 8 = 12 ≤ 20` nhưng do cộng thêm `12` ngày của đơn `#12` đã huỷ nên vượt 20 ngày và bị trả `409`. | Thay bằng `bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)` để chỉ tính các đơn có trạng thái `RESERVED` và `ACTIVE`. |
| 3 | `BookingService.heldDaysOfOtherBookings` (dòng 297–301) không loại trừ chính đơn `booking` đang gia hạn, sau đó dòng 321 lại cộng tiếp `lengthOf(booking.getStartDate(), newEndDate)`. | Số ngày cũ của chính đơn đang gia hạn bị đếm trùng 2 lần khi kiểm tra hạn mức 20 ngày, khiến các yêu cầu gia hạn hợp lệ bị chặn (`409 Conflict`). VD: `Nguyen Minh Anh` có `#1` (5 ngày) và `#7` (10 ngày); gia hạn `#1` thêm `5` ngày có tổng đúng `10 + 10 = 20` (được phép), nhưng mã lỗi tính `(5 + 10) + 10 = 25 > 20` → `409`. Tương tự `#10` (7 ngày) thêm `8` ngày bị tính `7 + 15 = 22 > 20` → `409`. | Trong `heldDaysOfOtherBookings`, thêm `.filter(other -> !other.getId().equals(booking.getId()))` trước khi tính tổng để chỉ cộng các đơn khác của cùng khách. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
