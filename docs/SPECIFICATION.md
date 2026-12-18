# Đặc tả Nghiệp vụ & Kiến trúc – DeskHub Booking (Đề 13)

## 1. Bối cảnh & Mục tiêu
Hệ thống nội bộ **DeskHub Booking** phục vụ lễ tân quản lý đơn thuê chỗ ngồi theo ngày tại 3 loại khu (`OPEN`, `QUIET`, `PRIVATE`). Dự án đã có sẵn chức năng xem danh sách khu, xem/lọc đơn theo trạng thái, tạo đơn mới (giới hạn 14 ngày, chặn khu hết chỗ). Tài liệu này đặc tả đầy đủ phần sửa lỗi và phát triển tiếp 3 nhóm nghiệp vụ **4.1, 4.2, 4.3** trên cả **Backend (Spring Boot 3 + JPA)**, **CSDL (MySQL 8)** và **Frontend (React + Vite)**.

---

## 2. Kiến trúc Module Sâu & Ranh giới Kiểm thử (Deep Modules & Test Seams)

Theo nguyên lý *Deep Modules*:
- **`BookingService` (Deep Domain Module)**: Đóng gói toàn bộ bất biến nghiệp vụ (chuẩn hoá tìm kiếm, kiểm tra sức chứa khu, chuyển trạng thái check-in, tính hạn mức 20 ngày, tính phí bậc thang gia hạn, quyết toán cọc trả chỗ, tổng hợp báo cáo tháng) đằng sau giao diện phương thức gọn nhẹ. Đây là **test seam chính** cho kiểm thử đơn vị/tích hợp.
- **HTTP Adapters (`BookingController`, `ReportController`) + Strict Request DTOs (`ExtendBookingRequest`, `CheckoutBookingRequest`)**: Mỏng, chỉ phụ trách ánh xạ đường dẫn REST, kiểm kiểu JSON nguyên thuỷ bằng `JsonNode` và uỷ quyền xuống `BookingService`.
- **Persistence (`BookingRepository`, `ExtensionLogRepository`)**: Lưu trữ trạng thái đơn và lịch sử gia hạn bền vững trong MySQL (`extension_logs` tự khởi tạo qua Hibernate DDL update).

---

## 3. Đặc tả Chi tiết Yêu cầu & Trường hợp Biên (Edge Cases)

### 3.1. Nhóm 4.1 – Tìm kiếm tên khách, Lọc loại khu & Check-in

#### A. Mở rộng `GET /api/bookings?status=&zoneType=&q=`
- **Đầu vào**:
  - `status` (tuỳ chọn): rỗng/không gửi hoặc một trong `RESERVED`, `ACTIVE`, `COMPLETED`, `CANCELLED`. Sai giá trị → `400`.
  - `zoneType` (tuỳ chọn): rỗng/không gửi hoặc một trong `OPEN`, `QUIET`, `PRIVATE` (phân biệt đúng mã enum chữ hoa). Giá trị khác 3 giá trị này (VD: `VIP`, `INVALID`, `"   "`) → `400`.
  - `q` (tuỳ chọn): từ khoá tìm theo `customerName`.
- **Quy tắc xử lý & Trường hợp biên**:
  - Cắt khoảng trắng hai đầu từ khoá `q.trim()`.
  - Nếu sau khi `trim()` chuỗi rỗng (`q` không truyền, `q=""`, hoặc `q="    "` toàn dấu cách): **không lọc theo tên**, trả mọi đơn khớp các bộ lọc còn lại.
  - So khớp chuỗi con (`contains`) **không phân biệt chữ hoa, chữ thường** (`toLowerCase(Locale.ROOT)`). Ví dụ: `q="bui"` khớp `Bui Thanh Mai` (`#8`, `#22`); `q="  Ly "` khớp `Ly Hoang Yen` (`#11`, `#12`).
  - Ba bộ lọc `status`, `zoneType`, `q` kết hợp đồng thời theo phép giao (`AND`), kết quả luôn sắp xếp tăng dần theo `id`. Ví dụ: `zoneType=QUIET&status=ACTIVE` trả về `#6`, `#8`.
- **Đầu ra**: `200 OK` – `{ "bookings": [ ... ] }`.

#### B. Check-in nhận chỗ `POST /api/bookings/{id}/checkin`
- **Quy tắc & Trường hợp biên (theo thứ tự ưu tiên mã lỗi)**:
  1. `id` không tồn tại trong bảng `bookings` → `404` (`{ "error": "Booking not found" }`).
  2. `booking.status != RESERVED` (đang `ACTIVE`, `COMPLETED`, hoặc `CANCELLED`) → `409`.
  3. Kiểm tra biên kỳ thuê với `TODAY`:
     - `TODAY < startDate` (chưa tới ngày bắt đầu, VD `#4` từ `2026-12-18` khi `TODAY = 2026-12-15`) → `409`.
     - `TODAY > endDate` (đã qua ngày kết thúc, VD `#21` kết thúc `2026-12-13`) → `409`.
     - `TODAY == startDate` (biên trái, VD `#1` bắt đầu `2026-12-15`) hoặc `TODAY == endDate` (biên phải) hoặc nằm giữa → **Hợp lệ**.
- **Cập nhật & Đầu ra**: Đổi `status = ACTIVE`, lưu MySQL, trả `200 OK` – `{ "booking": { ... } }`.

---

### 3.2. Nhóm 4.2 – Gia hạn chỗ ngồi theo ngày, Tính phí & Ghi lịch sử

#### A. Thiết kế bảng lịch sử MySQL `extension_logs`
Thực thể JPA `ExtensionLog` ánh xạ bảng `extension_logs`:
- `id`: `BIGINT AUTO_INCREMENT PRIMARY KEY`
- `booking_id`: `BIGINT NOT NULL` (liên kết tới `bookings.id`)
- `old_end_date`: `DATE NOT NULL` (ngày kết thúc trước khi gia hạn)
- `new_end_date`: `DATE NOT NULL` (ngày kết thúc sau khi gia hạn)
- `extra_days`: `INT NOT NULL` (số ngày thêm trong lần gia hạn này)
- `fee`: `INT NOT NULL` (phí gia hạn của lần này, VND)
- `extended_at`: `DATE NOT NULL` (ngày thực hiện gia hạn = `TODAY`)

#### B. API Gia hạn `POST /api/bookings/{id}/extend`
- **Body**: `{ "extraDays": <int> }`.
- **Quy tắc & Trường hợp biên**:
  1. **Tồn tại đơn**: `id` không có trong CSDL → `404`.
  2. **Kiểm kiểu & miền `extraDays` nghiêm ngặt**:
     - Không gửi body, thiếu trường `extraDays`, `extraDays` là `null`, chuỗi (`"3"`), số thực (`2.5`), boolean (`true`), hoặc số nguyên `< 1` hay `> 10` (VD `0`, `-2`, `11`) → `400`.
     - Chỉ chấp nhận JSON integer từ `1` đến `10`. (Lưu ý: giới hạn 14 ngày chỉ áp dụng lúc tạo đơn mới, đơn sau gia hạn dài hơn 14 ngày vẫn hợp lệ nếu không vi phạm trần 20 ngày).
  3. **Trạng thái đơn**: Chỉ cho phép `RESERVED` hoặc `ACTIVE`. Đơn `COMPLETED` hoặc `CANCELLED` → `409`.
  4. **Biên ngày quá hạn**:
     - `endDate < TODAY` (VD `#5` kết thúc `2026-12-14`, `#6` kết thúc `2026-12-10`, `#21` kết thúc `2026-12-13`) → `409` (buộc phải trả chỗ/xử lý khác, không gia hạn).
     - `endDate == TODAY` (biên đúng hôm nay, VD `#8` kết thúc `2026-12-15`) → **Vẫn gia hạn được**.
  5. **Biên số lần gia hạn**: `extensionCount >= 3` (VD `#9` đã có `extensionCount = 3`) → lần thứ 4 trả `409`.
  6. **Biên hạn mức 20 ngày của khách**:
     - Tìm mọi đơn có cùng `customerName` (so khớp chính xác từng ký tự) đang ở trạng thái `RESERVED` hoặc `ACTIVE` **khác với đơn đang gia hạn** (`other.id != booking.id`). Đơn `CANCELLED` (VD `#12` của `Ly Hoang Yen`) và `COMPLETED` **không cộng vào**.
     - Tính tổng: `totalHeldDays = sum(lengthOf(other.startDate, other.endDate)) + lengthOf(booking.startDate, newEndDate)` với `newEndDate = booking.endDate.plusDays(extraDays)`.
     - Biên `totalHeldDays == 20` → **Được phép** (VD `Nguyen Minh Anh` có `#1` 5 ngày + `#7` 10 ngày; `#1` thêm 5 ngày → `10 + 10 = 20` → hợp lệ).
     - Biên `totalHeldDays > 20` → `409` (`#1` thêm 6 ngày → `11 + 10 = 21` → `409`).
  7. **Biên sức chứa khu trong các ngày thêm**: Áp dụng **ADR-0001 (Quy tắc tự quyết Mục 4.3)** bên dưới — nếu bất kỳ ngày nào từ `oldEndDate + 1` đến `newEndDate` đã bị các đơn `RESERVED`/`ACTIVE` khác của cùng khu chiếm đủ `seatCount` → `409`.
  8. **Công thức phí gia hạn bậc thang & Bảo toàn giá khu**:
     - Đọc `dailyRate = zone.getDailyRate()` vào biến nguyên cục bộ (**tuyệt đối không gọi `zone.setDailyRate(...)`**).
     - `fullPriceDays = Math.min(extraDays, 5)`
     - `discountedDays = Math.max(0, extraDays - 5)`
     - `discountedRate = (int) Math.round(dailyRate * 0.7)`
     - `fee = fullPriceDays * dailyRate + discountedDays * discountedRate`
     - Ví dụ: `#10` (`Open Hall B`, `100.000`/ngày) thêm `8` ngày → `5 * 100.000 + 3 * 70.000 = 710.000`.
- **Cập nhật & Đầu ra (`@Transactional`)**:
  - Cập nhật `booking`: `endDate = newEndDate`, `extensionCount += 1`, `extensionFee += fee`.
  - Ghi 1 bản ghi vào `extension_logs` với `extendedAt = TODAY`.
  - Trả về `200 OK`:
    ```json
    {
      "booking": { ... },
      "fee": 710000,
      "history": [
        {
          "id": 1,
          "bookingId": 10,
          "oldEndDate": "2026-12-20",
          "newEndDate": "2026-12-28",
          "extraDays": 8,
          "fee": 710000,
          "extendedAt": "2026-12-15"
        }
      ]
    }
    ```

#### C. API Xem lịch sử gia hạn `GET /api/bookings/{id}/extensions`
- `id` không tồn tại → `404`.
- Trả về `200 OK` – `{ "bookingId": 10, "history": [ ... ] }` sắp xếp tăng dần theo `id` (đọc trực tiếp từ bảng `extension_logs` trong MySQL nên tải lại trang vẫn hiển thị đầy đủ).

---

### 3.3. Nhóm 4.3 – Quy tắc Tự quyết (ADR-0001), Trả chỗ & Báo cáo Tháng

#### A. ADR-0001: Quy tắc tự quyết – Gia hạn khi khu đã hết chỗ ở các ngày thêm
- **Câu hỏi nghiệp vụ**: Khi khách yêu cầu gia hạn một đơn `RESERVED` hoặc `ACTIVE` thêm `extraDays` ngày (khoảng ngày mới tăng thêm là từ `oldEndDate + 1` đến `newEndDate`), nếu có ít nhất một ngày trong khoảng ngày thêm này đã bị các đơn giữ chỗ khác (`RESERVED` hoặc `ACTIVE`) trong cùng khu chiếm đủ `seatCount` chỗ, hệ thống có cho phép gia hạn không, và xử lý chỗ ngồi/tiền phí như thế nào?
- **Quyết định**: **Không cho phép gia hạn (Chặn toàn bộ giao dịch với mã `409 Conflict`)**.
  - Hệ thống kiểm tra từng ngày `d` trong đoạn `[oldEndDate.plusDays(1), newEndDate]`.
  - Đếm số đơn giữ chỗ khác (`status IN (RESERVED, ACTIVE)` và `other.id != booking.id`) của cùng `zoneId` có `other.startDate <= d <= other.endDate`.
  - Nếu tồn tại bất kỳ ngày `d` nào có số đơn giữ chỗ khác `>= zone.seatCount`, hệ thống ném `409 Conflict` (`"Zone has no available seat on one or more extended days"`), giữ nguyên `endDate`, `extensionCount`, `extensionFee` của đơn và không ghi `extension_logs`.
  - Nếu mọi ngày thêm đều còn ít nhất 1 chỗ trống, giao dịch gia hạn được chấp nhận bình thường và tính phí bậc thang theo đúng mục 4.2.
- **Lý do chọn quyết định này**:
  1. **Tôn trọng giới hạn vật lý của khu**: Mỗi khu có số ghế hữu hạn `seatCount` (đặc biệt `Private Booth 1` và `Private Booth 2` chỉ có đúng `1` chỗ riêng biệt, không thể xếp 2 khách ngồi chồng lên nhau).
  2. **Bảo vệ đơn đã đặt trước**: Khách đặt sau (trạng thái `RESERVED`) đã ký kỳ thuê và đóng tiền cọc cho ngày đó; cho phép đơn trước gia hạn đè lên sẽ khiến khách đặt sau không thể check-in khi tới ngày.
  3. **Nhất quán toàn hệ thống**: Đồng bộ hoàn toàn với quy tắc tạo đơn mới ở Mục 3 ("rơi vào ngày hết chỗ → `409`") và đảm bảo tính nguyên tử (không tự ý cắt ngắn số ngày khách yêu cầu).
- **Ca kiểm thử chuẩn (trên dữ liệu `init.sql`)**:
  - Bối cảnh: Khu `5` (`Private Booth 1`, `seatCount = 1`, `dailyRate = 300.000`) đang có đơn `#3` (`Pham Gia Huy`, `ACTIVE`, `2026-12-10` → `2026-12-16`) và đơn `#4` (`Le Thu Ha`, `RESERVED`, `2026-12-18` → `2026-12-22`). Ngày `2026-12-17` đang trống (`0/1`), ngày `2026-12-18` đã đầy (`1/1` bởi `#4`).
  - **Ca bị chặn (`409`)**: Gửi `POST /api/bookings/3/extend` với `{"extraDays": 2}` (ngày thêm `12-17`, `12-18`) → Trả về `409 Conflict`, đơn `#3` giữ nguyên `endDate = 2026-12-16`, `extensionCount = 0`.
  - **Ca đối chứng thành công (`200`)**: Gửi `POST /api/bookings/3/extend` với `{"extraDays": 1}` (ngày thêm `12-17`) → Trả về `200 OK`, `endDate = 2026-12-17`, `fee = 300000`, `extensionCount = 1`.

#### B. API Trả chỗ & Quyết toán tiền cọc `POST /api/bookings/{id}/checkout`
- **Body**: `{ "cardReturned": true | false }`.
- **Quy tắc & Trường hợp biên**:
  1. `id` không có trong CSDL → `404`.
  2. Kiểm tra `cardReturned` nghiêm ngặt qua `JsonNode`: thiếu body, thiếu trường `cardReturned`, `null`, hoặc không phải kiểu JSON boolean nguyên bản (`"abc"`, `"true"`, `1`, `0`) → `400`.
  3. `booking.status != ACTIVE` (đơn `RESERVED` chưa check-in, `COMPLETED` đã trả chỗ, hoặc `CANCELLED`) → `409`.
  4. **Tính ngày quá hạn & phí quá hạn**:
     - `rawDiff = ChronoUnit.DAYS.between(booking.endDate, TODAY)`
     - `overstayDays = (int) Math.max(0L, rawDiff)`:
       - Trả trước `endDate` (VD `#3` kết thúc `12-16`, trả ngày `12-15`) → `overstayDays = 0`, không hoàn lại tiền thuê những ngày chưa ngồi.
       - Trả đúng `endDate` (VD `#8` kết thúc `12-15`) → `overstayDays = 0`.
       - Trả sau `endDate` (VD `#5` kết thúc `12-14`, trả `12-15`) → `overstayDays = 1`.
     - Trần tính phí 3 ngày: `overstayFee = Math.min(3, overstayDays) * zone.dailyRate`. (VD `#6` ở `Quiet Room 2` giá `180.000`/ngày, kết thúc `12-10`, trả `12-15` quá hạn 5 ngày → chỉ tính `3 * 180.000 = 540.000`).
  5. **Phí mất thẻ**: `cardFee = cardReturned ? 0 : 200_000`.
  6. **Quyết toán tiền cọc**:
     - Đặt `totalDeduction = overstayFee + cardFee`.
     - Nếu `booking.deposit >= totalDeduction`: `refundAmount = booking.deposit - totalDeduction`, `extraCharge = 0`.
     - Nếu `booking.deposit < totalDeduction`: `extraCharge = totalDeduction - booking.deposit`, `refundAmount = 0`.
  7. **Cập nhật & Đầu ra**:
     - Ghi `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`, `status = COMPLETED`, `checkoutDate = TODAY` vào đơn.
     - Trả về `200 OK` – `{ "booking": { ... } }`.
     - Sau khi đơn chuyển sang `COMPLETED`, mọi yêu cầu `checkin`, `extend`, hoặc `checkout` lặp lại trên đơn đó đều trả về `409`.

#### C. API Báo cáo tháng theo loại khu `GET /api/reports/monthly?month=YYYY-MM`
- **Kiểm tra tham số `month`**:
  - Không gửi, rỗng, sai khuôn dạng `^\d{4}-\d{2}$` (VD `2026-1`, `2026/11`, `abc`) hoặc tháng không tồn tại trong lịch (VD `2026-00`, `2026-13`) → `400`.
- **Quy tắc tổng hợp**:
  - Chỉ xét các đơn có `status == COMPLETED` và `checkoutDate != null` có `YearMonth.from(checkoutDate).equals(targetMonth)` (không xét `startDate` hay `endDate`).
  - Doanh thu mỗi đơn = `(long) bookingFee + extensionFee + overstayFee + cardFee` (không cộng `deposit`, không trừ `refundAmount`; lưu ý khi `extraCharge > 0` thì `deposit + extraCharge` đúng bằng `overstayFee + cardFee`, nên công thức đề cho phản ánh chính xác tổng tiền thu thực tế).
  - Kết quả luôn chứa đủ 3 mục theo thứ tự cố định `OPEN`, `QUIET`, `PRIVATE`; loại khu không có đơn hoàn tất trong tháng nhận `bookingCount = 0`, `revenue = 0`.
- **Đầu ra `200 OK`**:
  ```json
  {
    "month": "2026-11",
    "groups": [
      { "zoneType": "OPEN", "bookingCount": 2, "revenue": 1340000 },
      { "zoneType": "QUIET", "bookingCount": 1, "revenue": 750000 },
      { "zoneType": "PRIVATE", "bookingCount": 1, "revenue": 2100000 }
    ],
    "totalBookings": 4,
    "totalRevenue": 4190000
  }
  ```

---

### 3.4. Đặc tả Giao diện React (`frontend/`)
1. **Bộ lọc danh sách đơn**: Thêm ô chọn loại khu (`Tất cả loại khu`, `OPEN`, `QUIET`, `PRIVATE`) cạnh ô chọn trạng thái và ô tìm tên khách; thay đổi bất kỳ ô nào đều gọi lại `GET /api/bookings` kết hợp đủ 3 tham số.
2. **Thao tác trên từng dòng đơn trong bảng**:
   - Đơn `RESERVED`: hiển thị nút **Check-in** và nút **Gia hạn**.
   - Đơn `ACTIVE`: hiển thị nút **Gia hạn** và nút **Trả chỗ**.
   - Mọi đơn: có nút **Lịch sử** (kèm chỉ báo số lần đã gia hạn `extensionCount`) mở khu vực/hộp thoại xem danh sách các lần gia hạn đọc trực tiếp từ API `GET /api/bookings/{id}/extensions` trong MySQL, kèm chi tiết phí quyết toán cho đơn `COMPLETED`.
3. **Biểu mẫu Gia hạn & Trả chỗ**:
   - Gia hạn: ô nhập số ngày thêm (`1..10`) và nút xác nhận, hiển thị thông báo thành công kèm phí lần gia hạn vừa tính hoặc thông báo lỗi từ Backend.
   - Trả chỗ: hộp thoại/khu vực xác nhận chọn rõ trạng thái thẻ (**Đã trả thẻ** `cardReturned=true` / **Mất thẻ (+200.000 VND)** `cardReturned=false`), sau khi trả chỗ hiển thị rõ phí quá hạn, phí thẻ, tiền hoàn cọc hoặc thu thêm.
4. **Khu vực Báo cáo tháng theo loại khu**:
   - Ô chọn tháng (`<input type="month">` mặc định `2026-11` hoặc `2026-12`) + nút **Xem báo cáo**, hiển thị bảng 3 nhóm `OPEN`, `QUIET`, `PRIVATE` và dòng **Tổng cộng** (số đơn & doanh thu VND).

---

## 4. Phạm vi Không làm (Out of Scope)
Để giữ kho mã gọn sạch và không sửa lan ra ngoài yêu cầu chấm điểm, dự án **không thực hiện** các hạng mục sau:
1. **Không làm huỷ đơn / xoá đơn / sửa thông tin gốc**: Không thêm API chuyển đơn sang `CANCELLED`, xoá đơn, hay đổi khách/đổi khu/đổi `startDate` của đơn đã tạo.
2. **Không làm CRUD quản lý khu (`zones`)**: Không thêm/sửa/xoá khu hay thay đổi `dailyRate`, `seatCount`, `deposit` của khu.
3. **Không làm xác thực & phân quyền (Auth/RBAC)**: Ứng dụng là công cụ nội bộ cho bàn lễ tân theo đúng kiến trúc starter-kit.
4. **Không hoàn tiền thuê khi trả chỗ sớm**: Khách trả chỗ trước `endDate` không được hoàn lại `bookingFee` hay `extensionFee` của những ngày chưa ngồi.
5. **Không gia hạn một phần hoặc tự động chuyển khu**: Khi vướng ngày hết chỗ (ADR-0001), hệ thống từ chối `409` chứ không tự cắt ngắn số ngày hay chuyển khách sang khu khác.
6. **Không nạp lịch sử giả cho các đơn mẫu có sẵn trong `init.sql`**: Không sửa tệp `database/init.sql` và tệp `sample-agent.diff`.
