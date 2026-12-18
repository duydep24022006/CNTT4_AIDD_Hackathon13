# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** (điền)
- **Lớp:** (điền)
- **Link repository GitHub:** https://github.com/duydep24022006/CNTT4_AIDD_Hackathon001
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.19 (Temurin), Node.js v24.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

```text
Quy ước dự án cho agent : AGENTS.md  (mục 2: quy ước kiểm chứng được; mục 1: phân vai Superpowers + Matt Pocock Skills)
Từ điển miền            : GLOSSARY.md
Đặc tả                  : docs/SPECIFICATION.md  (mục 3: trường hợp biên; mục 4: phạm vi KHÔNG làm)
Quyết định gia hạn khi khu hết chỗ (mục 4.3): docs/SPECIFICATION.md, mục 3.3.A "ADR-0001"
   - Câu hỏi: ngày được thêm đã bị đơn khác giữ kín seatCount thì có cho gia hạn không?
   - Quyết định: KHÔNG, trả 409, không đổi đơn, không ghi lịch sử, không tính phí.
   - Lý do + ca kiểm (#3 +2 ngày → 409; #3 +1 ngày → 200, fee 300000): xem mục đó.
Kế hoạch chia bước có cách kiểm: docs/IMPLEMENTATION_PLAN.md
Bằng chứng thô (toàn bộ lệnh curl + phản hồi): docs/evidence/real-api-evidence.md
Kiểm thử tự động: deskhub-booking/backend/src/test/java/com/deskhub/BookingFeatureTests.java (11 test, gradlew test = BUILD SUCCESSFUL)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Chạy trên Backend thật + MySQL nạp lại `init.sql` gốc (`TODAY=2026-12-15`). Phản hồi dưới đây rút gọn (bỏ các trường `zone`, `extension*`...) — bản đầy đủ ở `docs/evidence/real-api-evidence.md`.

```shell
curl.exe -s "http://localhost:8080/api/bookings?q=bui"
curl.exe -s "http://localhost:8080/api/bookings?q=%20%20Ly%20"
curl.exe -s "http://localhost:8080/api/bookings?zoneType=QUIET&status=ACTIVE"
curl.exe -s "http://localhost:8080/api/bookings?zoneType=VIP"
curl.exe -s -X POST http://localhost:8080/api/bookings/999/checkin
curl.exe -s -X POST http://localhost:8080/api/bookings/4/checkin
curl.exe -s -X POST http://localhost:8080/api/bookings/21/checkin
curl.exe -s -X POST http://localhost:8080/api/bookings/3/checkin
curl.exe -s -X POST http://localhost:8080/api/bookings/1/checkin
```

```text
q=bui                 -> 200, id: 8, 22
q="  Ly "             -> 200, id: 11, 12
zoneType=QUIET&ACTIVE -> 200, id: 6, 8
zoneType=VIP          -> 400 {"error":"Invalid zoneType filter"}
checkin 999           -> 404 {"error":"Booking not found"}
checkin 4 (từ 12-18)  -> 409 {"error":"Check-in is only allowed within the booking period"}
checkin 21 (hết 12-13)-> 409 {"error":"Check-in is only allowed within the booking period"}
checkin 3 (đã ACTIVE) -> 409 {"error":"Only RESERVED bookings can be checked in"}
checkin 1             -> 200 {"booking":{"id":1,...,"status":"ACTIVE"}}
```

Giao diện: ô chọn "Lọc loại khu" và nút Check-in trên đơn RESERVED (đã kiểm tra trong trình duyệt, Console không có lỗi đỏ).

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Bodies JSON gửi bằng `-H "Content-Type: application/json" -d @tệp.json` (PowerShell 5.1 làm mất dấu nháy khi gõ trực tiếp).

```shell
POST /api/bookings/8/extend   {"extraDays":3}      # đơn kết thúc đúng hôm nay
POST /api/bookings/10/extend  {"extraDays":8}      # 5 ngày 100% + 3 ngày 70%
GET  /api/zones                                    # giá ngày khu sau khi gia hạn
POST /api/bookings/1/extend   {"extraDays":6}      # 11 + 10 = 21
POST /api/bookings/1/extend   {"extraDays":5}      # 10 + 10 = 20
POST /api/bookings/11/extend  {"extraDays":8}      # đơn #12 đã huỷ không cộng
POST /api/bookings/9/extend   {"extraDays":1}      # đã gia hạn 3 lần
POST /api/bookings/2/extend   {"extraDays":0} | {"extraDays":2.5} | {"extraDays":"3"} | {"extraDays":11}
POST /api/bookings/999/extend | /12/extend | /5/extend
GET  /api/bookings/10/extensions
```

```text
#8  +3  -> 200 fee=450000, endDate 2026-12-18, history[0]: 2026-12-15 -> 2026-12-18, extraDays 3, fee 450000, extendedAt 2026-12-15
#10 +8  -> 200 fee=710000 (5*100000 + 3*70000), endDate 2026-12-28, extensionCount 1, extensionFee 710000
GET /api/zones -> Open Hall B vẫn dailyRate 100000 (không bị đổi)
#1  +6  -> 409 "Customer total held days across RESERVED and ACTIVE bookings cannot exceed 20"
#1  +5  -> 200 fee=600000, endDate 2026-12-24 (đúng 20 ngày vẫn được)
#11 +8  -> 200 fee=1278000 (5*180000 + 3*126000), chỉ cộng 4+8 (đơn huỷ #12 không tính)
#9  +1  -> 409 "A booking can be extended at most 3 times"
#2 extraDays 0 / 2.5 / "3" / 11 -> 400 (cả 4 ca) "extraDays must be an integer between 1 and 10"
#999 -> 404 ; #12 (CANCELLED) -> 409 ; #5 (hết kỳ 12-14 < TODAY) -> 409 "Overdue bookings cannot be extended; please check out"
GET /api/bookings/10/extensions -> 200 history có 1 dòng (đọc từ bảng MySQL extension_logs)
```

Giao diện: nút Gia hạn, nút "Lịch sử (n)" đọc từ `GET /api/bookings/{id}/extensions` (tải lại trang vẫn còn; lịch sử mở được sau F5).

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

```shell
POST /api/bookings/3/extend    {"extraDays":2}   # quy tắc tự quyết (khu 1 chỗ, #4 giữ 12-18)
POST /api/bookings/3/extend    {"extraDays":1}
POST /api/bookings/999/checkout {"cardReturned":true}
POST /api/bookings/5/checkout   {} | {"cardReturned":"abc"}
POST /api/bookings/2/checkout   {"cardReturned":true}      # đơn RESERVED
POST /api/bookings/5/checkout   {"cardReturned":true}
POST /api/bookings/6/checkout   {"cardReturned":false}
POST /api/bookings/8/checkout   {"cardReturned":false}
POST /api/bookings/3/checkout   {"cardReturned":true}
POST /api/bookings/5/extend | /5/checkin                   # sau COMPLETED
GET  /api/reports/monthly?month=2026-11 | 2026-12 | 2026-13 | (không gửi)
```

```text
#3 +2 (ngày 12-18 đã kín bởi #4) -> 409 "Zone has no available seat on one or more extended days"
#3 +1 (ngày 12-17 còn trống)      -> 200 fee=300000, endDate 2026-12-17
checkout 999            -> 404
checkout #5 {} / "abc"  -> 400 "cardReturned is required and must be true or false"
checkout #2 (RESERVED)  -> 409 "Only ACTIVE bookings can be checked out"
#5 quá hạn 1 ngày, có thẻ -> 200 overstayFee 100000, cardFee 0, refundAmount 100000, extraCharge 0, checkoutDate 2026-12-15, COMPLETED
#6 quá hạn 5 ngày, mất thẻ -> 200 overstayFee 540000 (trần 3 ngày), cardFee 200000, refundAmount 0, extraCharge 240000
#8 (đã gia hạn đến 12-18), mất thẻ -> 200 overstayFee 0, cardFee 200000, refundAmount 200000
#3 trả sớm (hết 12-17), có thẻ -> 200 overstayFee 0, refundAmount 800000, bookingFee giữ 2100000
#5 sau COMPLETED: extend -> 409, checkin -> 409
report 2026-11 -> 200 OPEN 2 đơn 1340000 | QUIET 1 đơn 750000 | PRIVATE 1 đơn 2100000 | totalBookings 4, totalRevenue 4190000
report 2026-12 -> 200 OPEN 2/1300000 | QUIET 3/4840000 | PRIVATE 2/4400000 | tổng 7 đơn, 10540000
report 2026-13 -> 400 "month is not a valid calendar month"
report (thiếu) -> 400 "month must match YYYY-MM format"
```

Giao diện: nút Trả chỗ (chọn Đã trả thẻ / Mất thẻ) và khối "Báo cáo doanh thu tháng theo loại khu" có ô chọn tháng + nút Xem báo cáo.

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `calculateExtensionFee`: `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` (diff dòng 216) — sửa trực tiếp thực thể `Zone` đang được quản lý trong `@Transactional` | Hibernate dirty-checking ghi 70% giá vào bảng `zones`. Gia hạn #10 (Open Hall B, 100.000/ngày) thêm 8 ngày → khu 2 vĩnh viễn thành 70.000/ngày: mọi đơn tạo sau đó và mọi lần gia hạn sau đó của khu này bị tính sai giá (vi phạm "Gia hạn không được làm thay đổi giá ngày của khu"). | Đọc `dailyRate` vào biến cục bộ, không gọi `setDailyRate`: `fee = min(n,5)*rate + max(0,n-5)*Math.round(rate*0.7)`. |
| 2 | `heldDaysOfOtherBookings`: `findByCustomerNameAndStatusNot(name, COMPLETED)` (diff dòng 141 và 298) — chỉ loại COMPLETED | Đơn `CANCELLED` bị cộng vào hạn mức 20 ngày. Ly Hoang Yen: #11 (4 ngày) + #12 đã huỷ (12 ngày); #11 thêm 8 ngày phải là 4+8=12 → được, nhưng code tính 12 (huỷ) + 12 > 20 → trả 409 sai. | Chỉ lấy đơn `RESERVED`, `ACTIVE`: `findByCustomerNameAndStatusIn(name, [RESERVED, ACTIVE])`. |
| 3 | `extendBooking`: `heldDaysOfOtherBookings(booking) + lengthOf(booking.getStartDate(), newEndDate)` (diff dòng 321) — danh sách "đơn khác" gồm cả chính đơn đang gia hạn, rồi lại cộng độ dài mới của nó | Đơn bị đếm hai lần (độ dài cũ và độ dài mới). Nguyen Minh Anh: #1 (5 ngày) + #7 (10 ngày); #1 thêm 5 ngày phải là 10+10=20 → được, nhưng code tính 5+10 (kể cả #1 cũ) + 10 = 25 > 20 → 409 sai. | Loại đơn hiện tại khỏi danh sách: `.filter(o -> !o.getId().equals(booking.getId()))`. |

Ghi chú thêm: `extendBooking` trong diff kiểm tra `extraDays` (400) trước khi tìm đơn (404), nên id không tồn tại kèm `extraDays` sai trả 400 thay vì 404; mã nộp tuân thủ thứ tự 404 → 400 → 409 trong AGENTS.md. Việc diff chưa xử lý khu hết chỗ khi gia hạn không tính là lỗi (đề nêu rõ).

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Ghi chú: `git log` dưới đây là các commit trước commit nộp phiếu này (chính commit `docs(submission)` được thêm ngay sau đó).

```text
$ git log --oneline
f7edcb9 fix(frontend): add inline favicon to avoid console 404; docs: add raw API evidence
7198dd5 feat(frontend): add zoneType filter, check-in, extension history, checkout, and monthly report UI
f6302c6 feat(backend): add checkout deposit settlement and monthly zone report (4.3)
b58970f feat(backend): implement search fix, zoneType filter, check-in, and booking extension with history (4.1, 4.2)
03eb205 docs: add project conventions, glossary, specification, and implementation plan
154ad54 chore: initial starter-kit

$ git diff --stat 154ad54 HEAD
 AGENTS.md                                          |  51 +++
 GLOSSARY.md                                        |  21 +
 deskhub-booking/backend/build.gradle               |   1 +
 .../com/deskhub/controller/BookingController.java  |  31 +-
 .../com/deskhub/controller/ReportController.java   |  23 +
 .../com/deskhub/dto/CheckoutBookingRequest.java    |  18 +
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  18 +
 .../com/deskhub/dto/MonthlyReportResponse.java     |  16 +
 .../main/java/com/deskhub/model/ExtensionLog.java  |  56 +++
 .../com/deskhub/repository/BookingRepository.java  |   2 +
 .../deskhub/repository/ExtensionLogRepository.java |   9 +
 .../java/com/deskhub/service/BookingService.java   | 195 +++++++-
 .../test/java/com/deskhub/BookingFeatureTests.java | 499 +++++++++++++++++++++
 deskhub-booking/frontend/index.html                |   1 +
 deskhub-booking/frontend/src/App.jsx               | 475 +++++++++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  42 +-
 deskhub-booking/frontend/src/styles.css            |  83 +++-
 docs/IMPLEMENTATION_PLAN.md                        | 193 ++++++++
 docs/SPECIFICATION.md                              | 195 ++++++++
 docs/evidence/real-api-evidence.md                 | 361 +++++++++++++++
 20 files changed, 2264 insertions(+), 26 deletions(-)

$ git diff --stat 154ad54 HEAD -- sample-agent.diff deskhub-booking/database/init.sql deskhub-booking/.env.example
(rỗng)

$ git ls-files | grep -E "\.env$|build/|\.gradle/|node_modules|dist/|backend/bin"
(rỗng)

$ git status --short
(rỗng)

$ npm run build   (frontend/)
vite v5.4.21 building for production...
✓ 32 modules transformed.
dist/index.html                   0.46 kB │ gzip:  0.30 kB
dist/assets/index-6U-M4aUB.css    2.24 kB │ gzip:  0.87 kB
dist/assets/index-DxaUGx9u.js   154.35 kB │ gzip: 49.38 kB
✓ built in 540ms        (exit code 0)

$ gradlew test   (backend/)  -> BUILD SUCCESSFUL (11 tests)
```

Nhận xét phạm vi: chỉ sửa trong `backend/src`, `backend/build.gradle` (thêm `junit-platform-launcher` để Gradle 9 chạy được JUnit), `frontend/src`, `frontend/index.html` (favicon inline tránh 404 đỏ ở Console) và tài liệu; không sửa `sample-agent.diff`, `database/init.sql`, `.env.example`; không commit `.env`, build, `.gradle`, `node_modules`, `dist`. `grep LocalDate.now|CURDATE` trong `backend/src/main` ra 0 kết quả.
