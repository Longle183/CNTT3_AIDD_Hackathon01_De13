# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** (Điền họ và tên sinh viên)
- **Lớp:** (Điền lớp)
- **Link repository GitHub:** https://github.com/Longle183/CNTT3_AIDD_Hackathon01_De13
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.9 (GraalVM CE 17.0.9), Node.js v22.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
- Quy ước dự án cho agent: AGENTS.md
- Tài liệu đặc tả (gồm trường hợp biên, phạm vi không làm): docs/SPEC.md
- Quy tắc tự quyết cho trường hợp gia hạn khi khu đã hết chỗ (mục 4.3): docs/SPEC.md — Mục "2.3. Quy tắc tự quyết — Gia hạn khi khu đã hết chỗ (4.3)"
  (Quyết định: từ chối gia hạn với 409 Conflict nếu bất kỳ ngày thêm nào đã đủ seat_count của khu; ca kiểm: đơn #3 Private Booth 1 thêm 2 ngày rơi vào 2026-12-18 đã có #4 giữ chỗ -> 409)
- Kế hoạch chia bước kèm cách kiểm chứng: docs/PLAN.md
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
# Nạp init.sql vào MySQL 8.0, khởi động backend Spring Boot tại http://localhost:8080 (TODAY = 2026-12-15)
curl -i "http://localhost:8080/api/bookings?q=bui"
curl -i "http://localhost:8080/api/bookings?q=%20Ly"
curl -i "http://localhost:8080/api/bookings?zoneType=QUIET&status=ACTIVE"
curl -i "http://localhost:8080/api/bookings?zoneType=VIP"
curl -i -X POST "http://localhost:8080/api/bookings/1/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/4/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/21/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
[4.1] Search bui (case-insensitive) | GET /api/bookings?q=bui
HTTP 200
{"bookings":[{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":22,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Bui Thanh Mai","startDate":"2026-11-16","endDate":"2026-11-18","bookingFee":300000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-11-18"}]}

[4.1] Search leading space Ly | GET /api/bookings?q=%20Ly
HTTP 200
{"bookings":[{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-19","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":12,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-20","endDate":"2026-12-31","bookingFee":2160000,"deposit":500000,"status":"CANCELLED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}

[4.1] Filter QUIET + ACTIVE | GET /api/bookings?zoneType=QUIET&status=ACTIVE
HTTP 200
{"bookings":[{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}

[4.1] Invalid zoneType | GET /api/bookings?zoneType=VIP
HTTP 400
{"error":"Invalid zoneType filter"}

[4.1] Check-in #1 (valid) | POST /api/bookings/1/check-in
HTTP 200
{"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-19","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}

[4.1] Check-in #4 (future) | POST /api/bookings/4/check-in
HTTP 409
{"error":"Check-in is only allowed within the booking period"}

[4.1] Check-in #21 (expired) | POST /api/bookings/21/check-in
HTTP 409
{"error":"Check-in is only allowed within the booking period"}

[4.1] Check-in #999 (not found) | POST /api/bookings/999/check-in
HTTP 404
{"error":"Booking not found"}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 6}'     "http://localhost:8080/api/bookings/1/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 5}'     "http://localhost:8080/api/bookings/1/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 8}'     "http://localhost:8080/api/bookings/10/extend"
curl -i "http://localhost:8080/api/zones"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 8}'     "http://localhost:8080/api/bookings/11/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 1}'     "http://localhost:8080/api/bookings/9/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 2}'     "http://localhost:8080/api/bookings/5/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 2.5}'   "http://localhost:8080/api/bookings/1/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": "abc"}' "http://localhost:8080/api/bookings/1/extend"
curl -i "http://localhost:8080/api/bookings/10/extensions"
```

```text
[4.2] Extend #1 +6 days (over 20-day quota) | POST /api/bookings/1/extend {"extraDays": 6}
HTTP 409
{"error":"Customer total RESERVED/ACTIVE days cannot exceed 20 days"}

[4.2] Extend #1 +5 days (1-5 days, exact 20 quota) | POST /api/bookings/1/extend {"extraDays": 5}
HTTP 200
{"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-24","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":1,"extensionFee":600000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":600000,"history":[{"id":1,"bookingId":1,"previousEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"extendedDate":"2026-12-15"}]}

[4.2] Extend #10 +8 days (>=6 days tiered fee) | POST /api/bookings/10/extend {"extraDays": 8}
HTTP 200
{"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Ngo Bao Chau","startDate":"2026-12-14","endDate":"2026-12-28","bookingFee":700000,"deposit":200000,"status":"ACTIVE","extensionCount":1,"extensionFee":710000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":710000,"history":[{"id":2,"bookingId":10,"previousEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedDate":"2026-12-15"}]}

[4.2] Verify zones dailyRate unchanged | GET /api/zones
HTTP 200
{"zones":[{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},{"id":6,"name":"Private Booth 2","zoneType":"PRIVATE","seatCount":1,"dailyRate":250000,"deposit":600000}]}

[4.2] Extend #11 +8 days (ignores cancelled #12) | POST /api/bookings/11/extend {"extraDays": 8}
HTTP 200
{"booking":{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-27","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":1,"extensionFee":1278000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"fee":1278000,"history":[{"id":3,"bookingId":11,"previousEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"extendedDate":"2026-12-15"}]}

[4.2] Extend #9 (4th extension) | POST /api/bookings/9/extend {"extraDays": 1}
HTTP 409
{"error":"A booking can be extended at most 3 times"}

[4.2] Extend #5 (overdue) | POST /api/bookings/5/extend {"extraDays": 2}
HTTP 409
{"error":"Booking has already passed its endDate and cannot be extended"}

[4.2] Extend #1 decimal extraDays | POST /api/bookings/1/extend {"extraDays": 2.5}
HTTP 400
{"error":"extraDays must be an integer from 1 to 10"}

[4.2] Extend #1 string extraDays | POST /api/bookings/1/extend {"extraDays": "abc"}
HTTP 400
{"error":"extraDays must be an integer from 1 to 10"}

[4.2] Get #10 extension history from MySQL | GET /api/bookings/10/extensions
HTTP 200
{"history":[{"id":2,"bookingId":10,"previousEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedDate":"2026-12-15"}]}
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
curl -i -X POST -H "Content-Type: application/json" -d '{"extraDays": 2}'        "http://localhost:8080/api/bookings/3/extend"
curl -i -X POST -H "Content-Type: application/json" -d '{"cardReturned": true}'  "http://localhost:8080/api/bookings/5/checkout"
curl -i -X POST -H "Content-Type: application/json" -d '{"cardReturned": false}' "http://localhost:8080/api/bookings/6/checkout"
curl -i -X POST -H "Content-Type: application/json" -d '{}'                      "http://localhost:8080/api/bookings/8/checkout"
curl -i -X POST -H "Content-Type: application/json" -d '{"cardReturned": true}'  "http://localhost:8080/api/bookings/2/checkout"
curl -i "http://localhost:8080/api/reports/monthly?month=2026-11"
curl -i "http://localhost:8080/api/reports/monthly?month=2026-13"
```

```text
[4.3] Extend #3 +2 days (zone full on 12-18, self-decided rule) | POST /api/bookings/3/extend {"extraDays": 2}
HTTP 409
{"error":"The zone has no free seat on at least one day of the extension period"}

[4.3] Checkout #5 (1 day overstay, card returned) | POST /api/bookings/5/checkout {"cardReturned": true}
HTTP 200
{"booking":{"id":5,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Vo Lan Chi","startDate":"2026-12-08","endDate":"2026-12-14","bookingFee":700000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15"}}

[4.3] Checkout #6 (5 days overstay capped 3, card lost) | POST /api/bookings/6/checkout {"cardReturned": false}
HTTP 200
{"booking":{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15"}}

[4.3] Checkout #8 missing cardReturned | POST /api/bookings/8/checkout {}
HTTP 400
{"error":"cardReturned must be a boolean (true or false)"}

[4.3] Checkout #2 RESERVED not checked in | POST /api/bookings/2/checkout {"cardReturned": true}
HTTP 409
{"error":"Only ACTIVE bookings can be checked out"}

[4.3] Monthly report 2026-11 | GET /api/reports/monthly?month=2026-11
HTTP 200
{"month":"2026-11","groups":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}],"totalBookings":4,"totalRevenue":4190000}

[4.3] Monthly report invalid 2026-13 | GET /api/reports/monthly?month=2026-13
HTTP 400
{"error":"month is not a valid calendar month"}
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
$ git log --oneline
3031e75 test(4.5): add end-to-end HTTP scenario test on init.sql dataset
88eeba6 docs(4.5): add AGENTS.md, SPEC.md with self-decided rule, and PLAN.md
3a2b02a docs(4.4): document 3 bugs in sample-agent.diff in submission.md
693215b feat(4.3): add booking checkout, deposit settlement, and monthly revenue report
efef28b feat(4.2): add booking extension, tiered fee calculation, and MySQL history
03b3e1b feat(4.1): fix customer search, add zoneType filter and booking check-in
3d2f81c chore: initial commit with starter-kit

$ git diff --stat 3d2f81c HEAD
 AGENTS.md                                          |  29 ++
 docs/PLAN.md                                       |  41 ++
 docs/SPEC.md                                       |  68 ++++
 .../com/deskhub/controller/BookingController.java  |  33 +-
 .../com/deskhub/controller/ReportController.java   |  23 ++
 .../com/deskhub/dto/CheckoutBookingRequest.java    |  15 +
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  15 +
 .../com/deskhub/dto/ExtendBookingResponse.java     |  29 ++
 .../com/deskhub/dto/MonthlyReportResponse.java     |  33 ++
 .../com/deskhub/dto/ZoneTypeReportRow.java         |  27 ++
 .../com/deskhub/model/BookingExtension.java        |  51 +++
 .../repository/BookingExtensionRepository.java     |   9 +
 .../com/deskhub/repository/BookingRepository.java  |   5 +
 .../java/com/deskhub/service/BookingService.java   | 246 +++++++++++-
 .../com/deskhub/EndToEndScenarioTest.java          | 242 ++++++++++++
 .../deskhub/controller/BookingControllerTest.java  | 139 +++++++
 .../deskhub/controller/ReportControllerTest.java   |  61 +++
 .../com/deskhub/service/BookingServiceTest.java    | 417 +++++++++++++++++++++
 starter-kit/deskhub-booking/frontend/src/App.jsx   | 298 ++++++++++++++-
 .../frontend/src/api/bookingsApi.js                |  42 ++-
 .../deskhub-booking/frontend/src/styles.css        |   6 +
 starter-kit/submission.md                          |   6 +-
 22 files changed, 1818 insertions(+), 17 deletions(-)

$ git status
On branch main
Your branch is up to date with 'origin/main'.
nothing to commit, working tree clean

$ npm run build (trong starter-kit/deskhub-booking/frontend)
> deskhub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-C_9WFz16.css    1.31 kB │ gzip:  0.59 kB
dist/assets/index-DlFdhd3e.js   152.83 kB │ gzip: 48.91 kB
✓ built in 640ms
```

**Nhận xét phạm vi sửa:** Không có tệp nào bị sửa ngoài phạm vi yêu cầu; `starter-kit/sample-agent.diff` và `database/init.sql` được giữ nguyên, các thư mục/tệp bỏ qua (`.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`) đều không bị commit lên Git.
