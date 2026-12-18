# DeskHub Booking Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` with `superpowers:test-driven-development` and `superpowers:verification-before-completion` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Hoàn thành sửa lỗi tìm kiếm và phát triển đầy đủ các nhóm chức năng 4.1 (lọc loại khu, check-in), 4.2 (gia hạn chỗ ngồi, tính phí bậc thang, lưu lịch sử MySQL), 4.3 (quy tắc chặn gia hạn khi khu hết chỗ, trả chỗ quyết toán cọc, báo cáo tháng theo loại khu) trên Backend Spring Boot, MySQL và Frontend React, kèm phản biện `sample-agent.diff` (4.4) và bằng chứng chạy thật vào `submission.md` (4.5).

**Architecture:** Đặt toàn bộ bất biến nghiệp vụ và công thức tính tiền vào deep module `BookingService` với `TODAY` được tiêm qua cấu hình `deskhub.today`. Các controller REST (`BookingController`, `ReportController`) chỉ đóng vai trò HTTP adapter mỏng kết hợp các DTO dùng `JsonNode` (`ExtendBookingRequest`, `CheckoutBookingRequest`) để kiểm kiểu JSON nghiêm ngặt. Thực thể JPA `ExtensionLog` tự tạo bảng `extension_logs` qua Hibernate `ddl-auto=update` mà không cần đụng tới `database/init.sql`.

**Tech Stack:** Java 17, Spring Boot 3.3.5, Spring Data JPA, MySQL 8.0, JUnit 5 + Mockito/MockMvc, React 18, Vite 5.

**Spec:** [docs/SPECIFICATION.md](SPECIFICATION.md) · **Conventions:** [AGENTS.md](../AGENTS.md) · **Glossary:** [GLOSSARY.md](../GLOSSARY.md)

## Global Constraints
- `TODAY` luôn lấy từ `BookingService.getToday()` (`DESKHUB_TODAY=2026-12-15` trong `.env`), cấm dùng `LocalDate.now()`.
- Không viết cứng `id`, tên khách, ngày hay số tiền mẫu; không sửa `database/init.sql` và `sample-agent.diff`.
- Thứ tự kiểm lỗi cho API theo đơn `{id}`: không tồn tại `id` → `404`; sai dữ liệu đầu vào → `400`; sai trạng thái hoặc vi phạm quy tắc nghiệp vụ → `409`. Lỗi trả về `{ "error": "..." }`.
- Tiền là số nguyên VND (`int` cho phí đơn lẻ, `long` cho doanh thu báo cáo), không làm thay đổi `Zone.dailyRate` trong CSDL.
- Không commit `.env`, `backend/build/`, `backend/.gradle/`, `backend/bin/`, `frontend/node_modules/`, `frontend/dist/`.

## Review Focus
1. `extraDays` nhận giá trị số thực `2.5`, chuỗi `"3"`, boolean `true`, hoặc `null` trong JSON → phải bị `ExtendBookingRequest` chặn `400` thay vì bị Jackson ép kiểu ngầm.
2. `cardReturned` nhận `"true"`, `"abc"`, `1`, `null` hoặc body rỗng `{}` khi trả chỗ → phải bị `CheckoutBookingRequest` chặn `400`.
3. Tính phí gia hạn từ 6 ngày trở lên trong hàm `@Transactional` → cấm gọi `zone.setDailyRate(...)` khiến Hibernate dirty-checking ghi đè giá gốc của khu xuống MySQL.
4. Tính hạn mức 20 ngày khi gia hạn → phải chỉ lọc `status IN (RESERVED, ACTIVE)`, loại trừ `booking.id` hiện tại để không cộng trùng ngày cũ và bỏ qua đơn `CANCELLED` / `COMPLETED`.
5. Kiểm tra khu hết chỗ khi gia hạn (ADR-0001) → chỉ kiểm tra trên đoạn ngày mới thêm `[oldEndDate + 1, newEndDate]` và loại trừ chính đơn đang gia hạn.

---

### Task 1: Chốt tài liệu chuẩn bị trước khi giao việc (Commit #2)

**Files:**
- Create: `AGENTS.md`
- Create: `GLOSSARY.md`
- Create: `docs/SPECIFICATION.md`
- Create: `docs/IMPLEMENTATION_PLAN.md`

- [ ] **Step 1: Rà soát tính đầy đủ của 4 tệp tài liệu so với mục 4.3 & 4.5**
  - Kiểm tra `AGENTS.md` có quy ước cụ thể, kiểm chứng được.
  - Kiểm tra `docs/SPECIFICATION.md` có đủ trường hợp biên, mục `Out of Scope` và mục `ADR-0001` (câu hỏi, quyết định chặn `409`, lý do, ca kiểm `#3` & `#4`).
  - Kiểm tra `docs/IMPLEMENTATION_PLAN.md` chia bước rõ ràng và mỗi bước đều có lệnh kiểm chứng.

- [ ] **Step 2: Xin xác nhận từ người dùng trước khi sửa mã nguồn sản phẩm**

- [ ] **Step 3: Tạo Commit #2 lưu mốc chuẩn bị trước khi code**
  - Run: `git add AGENTS.md GLOSSARY.md docs/SPECIFICATION.md docs/IMPLEMENTATION_PLAN.md; git commit -m "docs: add project conventions, glossary, specification, and implementation plan"`
  - Cách kiểm: `git log --oneline` hiển thị commit gốc `starter-kit` đứng đầu và commit `docs:` kế tiếp; `git diff HEAD~1 -- deskhub-booking/ sample-agent.diff` hoàn toàn rỗng.

---

### Task 2: Backend & Tests cho Mục 4.1 (Tìm tên khách, Lọc `zoneType`, Check-in)

**Files:**
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- Create: `deskhub-booking/backend/src/test/java/com/deskhub/BookingFeatureTests.java`

**Interfaces:**
- `BookingService.listBookings(String statusFilter, String zoneTypeFilter, String keyword) -> List<Booking>`
- `BookingService.checkInBooking(Long bookingId) -> Booking`
- `GET /api/bookings?status=&zoneType=&q=` -> `200 { "bookings": List<Booking> }` | `400 { "error": String }`
- `POST /api/bookings/{id}/checkin` -> `200 { "booking": Booking }` | `404` | `409`

- [ ] **Step 1: Viết JUnit tests cho mục 4.1 trong `BookingFeatureTests.java`**
  - Test tìm `q="bui"`, `q="  Ly "` (không phân biệt hoa thường, cắt dấu cách 2 đầu), `q="   "` (trả toàn bộ), kết hợp `status=ACTIVE&zoneType=QUIET`, `zoneType=INVALID` → `400`.
  - Test `checkInBooking`: đơn `RESERVED` có `startDate <= TODAY <= endDate` → `ACTIVE`; đơn không tồn tại → `404`; đơn đang `ACTIVE`/`COMPLETED`/`CANCELLED` → `409`; đơn chưa tới ngày (`startDate > TODAY`) hoặc đã hết kỳ (`endDate < TODAY`) → `409`.

- [ ] **Step 2: Chạy test xác nhận trạng thái Red (chưa có hàm mới)**
  - Run (trong `deskhub-booking/backend`): `.\gradlew.bat test`
  - Expected: FAIL do chưa cập nhật chữ ký `listBookings` và chưa có `checkInBooking`.

- [ ] **Step 3: Cài đặt `listBookings` mở rộng và `checkInBooking` trong `BookingService` & `BookingController`**
  - Chuẩn hoá `keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT)`.
  - Parse `zoneTypeFilter` bằng `ZoneType.valueOf(zoneTypeFilter)`, ném `ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter")` nếu sai.
  - Cài đặt `checkInBooking(Long id)` kiểm tra `404` → trạng thái `RESERVED` (`409`) → `today` trong `[startDate, endDate]` (`409`) → lưu `BookingStatus.ACTIVE`.

- [ ] **Step 4: Chạy JUnit tests xác nhận Green**
  - Run (trong `deskhub-booking/backend`): `.\gradlew.bat test`
  - Expected: `BUILD SUCCESSFUL`, toàn bộ test mục 4.1 PASS.

---

### Task 3: Backend & Tests cho Mục 4.2 + Quy tắc tự quyết 4.3 (Gia hạn & Lịch sử MySQL)

**Files:**
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/model/ExtensionLog.java`
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/repository/ExtensionLogRepository.java`
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/dto/ExtendBookingRequest.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/repository/BookingRepository.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- Modify: `deskhub-booking/backend/src/test/java/com/deskhub/BookingFeatureTests.java`

**Interfaces:**
- `ExtendBookingRequest.getStrictExtraDays() -> Integer` (dùng `JsonNode`, trả `null` nếu không phải JSON integer).
- `BookingService.extendBooking(Long bookingId, Integer extraDays) -> Map<String, Object>` (`booking`, `fee`, `history`)
- `BookingService.getExtensionHistory(Long bookingId) -> List<ExtensionLog>`
- `POST /api/bookings/{id}/extend` -> `200 { "booking": Booking, "fee": int, "history": List<ExtensionLog> }` | `404` | `400` | `409`
- `GET /api/bookings/{id}/extensions` -> `200 { "bookingId": Long, "history": List<ExtensionLog> }` | `404`

- [ ] **Step 1: Viết JUnit tests cho mục 4.2 và quy tắc hết chỗ ADR-0001**
  - Phí thêm 1–5 ngày (`100%`), thêm 6–10 ngày (`5 * 100% + (n-5) * 70%`) và kiểm chứng `zone.getDailyRate()` không bị biến đổi sau khi gia hạn!
  - Kiểm kiểu `ExtendBookingRequest`: `null`, `"3"`, `2.5`, `true`, `0`, `11` → `400`; mã đơn không tồn tại → `404`.
  - Chặn `COMPLETED`/`CANCELLED` → `409`; chặn `endDate < TODAY` → `409`; cho phép `endDate == TODAY`; chặn `extensionCount == 3` (lần 4) → `409`.
  - Hạn mức 20 ngày: tổng đúng `20` (VD `#1` 5 ngày + `#7` 10 ngày + thêm 5 ngày) → PASS; thêm 6 ngày (`21`) → `409`; khách có đơn `CANCELLED` (`#11` + `#12`) không bị cộng đơn huỷ.
  - Quy tắc ADR-0001: `#3` tại khu 1 chỗ thêm 1 ngày (`12-17` trống) → PASS; thêm 2 ngày (`12-18` vướng `#4`) → `409`.

- [ ] **Step 2: Chạy test xác nhận Red, sau đó cài đặt `ExtensionLog`, `ExtensionLogRepository`, `ExtendBookingRequest` và logic trong `BookingService` / `BookingController`**
  - Dùng `bookingRepository.findByCustomerNameAndStatusIn(customerName, ACTIVE_STATUSES)` và lọc `!other.getId().equals(booking.getId())`.
  - Tách hàm `isZoneFullForExtension(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId)` kiểm tra đoạn `[oldEndDate.plusDays(1), newEndDate]`.

- [ ] **Step 3: Chạy JUnit tests xác nhận Green và Commit #3 (Backend 4.1 + 4.2)**
  - Run: `.\gradlew.bat test` -> `BUILD SUCCESSFUL`.
  - Commit: `git add deskhub-booking/backend; git commit -m "feat(backend): implement search fix, zoneType filter, check-in, and booking extension with history (4.1, 4.2)"`

---

### Task 4: Backend & Tests cho Mục 4.3 (Trả chỗ quyết toán cọc & Báo cáo tháng)

**Files:**
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/dto/CheckoutBookingRequest.java`
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/dto/MonthlyReportResponse.java`
- Create: `deskhub-booking/backend/src/main/java/com/deskhub/controller/ReportController.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/service/BookingService.java`
- Modify: `deskhub-booking/backend/src/main/java/com/deskhub/controller/BookingController.java`
- Modify: `deskhub-booking/backend/src/test/java/com/deskhub/BookingFeatureTests.java`

**Interfaces:**
- `CheckoutBookingRequest.getStrictCardReturned() -> Boolean` (dùng `JsonNode.isBoolean()`, trả `null` nếu thiếu hoặc không phải boolean).
- `BookingService.checkoutBooking(Long bookingId, Boolean cardReturned) -> Booking`
- `BookingService.getMonthlyReport(String monthParam) -> MonthlyReportResponse`
- `POST /api/bookings/{id}/checkout` -> `200 { "booking": Booking }` | `404` | `400` | `409`
- `GET /api/reports/monthly?month=YYYY-MM` -> `200 MonthlyReportResponse` | `400`

- [ ] **Step 1: Viết JUnit tests cho trả chỗ và báo cáo tháng**
  - Trả chỗ đúng hạn/sớm (`overstayDays = 0`), quá hạn 1–3 ngày (`#5` trả thẻ → hoàn `100.000`), quá hạn > 3 ngày chạm trần 3 ngày + mất thẻ vượt cọc (`#6` mất thẻ → `overstayFee = 540.000`, `cardFee = 200.000`, `extraCharge = 240.000`, `refundAmount = 0`).
  - Lỗi trả chỗ: không tồn tại → `404`; thiếu `cardReturned` hoặc `"abc"`/`"true"`/`1` → `400`; đơn `RESERVED`/`COMPLETED` → `409`; đơn sau `COMPLETED` gọi lại `checkin` hoặc `extend` → `409`.
  - Báo cáo tháng: `month=2026-11` khớp chính xác `OPEN (2, 1.340.000)`, `QUIET (1, 750.000)`, `PRIVATE (1, 2.100.000)`, tổng `(4, 4.190.000)`; tháng không có đơn trả 3 nhóm `0`; `month` thiếu hoặc `2026-13` → `400`.

- [ ] **Step 2: Cài đặt `CheckoutBookingRequest`, `MonthlyReportResponse`, `ReportController` và các hàm trong `BookingService` / `BookingController`**

- [ ] **Step 3: Chạy toàn bộ JUnit tests xác nhận Green và Commit #4 (Backend 4.3)**
  - Run: `.\gradlew.bat test` -> `BUILD SUCCESSFUL`.
  - Commit: `git add deskhub-booking/backend; git commit -m "feat(backend): add checkout deposit settlement and monthly zone report (4.3)"`

---

### Task 5: Giao diện React (Mục 4.1 – 4.3) & Kiểm chứng Build (Commit #5)

**Files:**
- Modify: `deskhub-booking/frontend/src/api/bookingsApi.js`
- Modify: `deskhub-booking/frontend/src/App.jsx`
- Modify: `deskhub-booking/frontend/src/styles.css`

**Interfaces (`bookingsApi.js`):**
- `fetchBookings({ status, zoneType, q })`
- `checkInBooking(id)`
- `extendBooking(id, extraDays)`
- `fetchExtensionHistory(id)`
- `checkoutBooking(id, cardReturned)`
- `fetchMonthlyReport(month)`

- [ ] **Step 1: Bổ sung các hàm gọi API vào `bookingsApi.js`**

- [ ] **Step 2: Cập nhật `App.jsx` và `styles.css` giữ nguyên các chức năng tạo đơn/lọc trạng thái có sẵn**
  - Thêm ô chọn loại khu (`OPEN`, `QUIET`, `PRIVATE`) vào thanh lọc.
  - Thêm cột thao tác trên bảng đơn: nút **Check-in** (đơn `RESERVED`), nút **Gia hạn** (đơn `RESERVED` / `ACTIVE`), nút **Trả chỗ** (đơn `ACTIVE`), nút **Lịch sử** (xem lịch sử gia hạn từ MySQL & chi tiết quyết toán cọc).
  - Thêm hộp thoại/panel thao tác **Gia hạn** (`extraDays` 1..10), **Trả chỗ** (chọn Đã trả thẻ / Mất thẻ), xem **Lịch sử gia hạn**, và thẻ **Báo cáo tháng theo loại khu** (`month` dạng `YYYY-MM`).

- [ ] **Step 3: Kiểm chứng `npm run build` sạch lỗi và Commit #5**
  - Run (trong `deskhub-booking/frontend`): `npm install` (nếu chưa có `node_modules`) rồi `npm run build`.
  - Expected: Build thành công `dist/`, không có lỗi hay cảnh báo đỏ.
  - Commit: `git add deskhub-booking/frontend; git commit -m "feat(frontend): add zoneType filter, check-in, extension history, checkout, and monthly report UI"`

---

### Task 6: Kiểm chứng Chạy thật E2E (MySQL + Backend + Browser), Phản biện `sample-agent.diff` & Hoàn thiện `submission.md` (Commit #6)

**Files:**
- Modify: `submission.md` (tuyệt đối không sửa `sample-agent.diff` và `database/init.sql`)

- [ ] **Step 1: Nạp lại `database/init.sql` sạch vào MySQL 8 và khởi chạy Backend thật bằng `gradlew.bat bootRun`**
  - Kiểm tra `GET http://localhost:8080/api/health` trả về `"today":"2026-12-15"`.

- [ ] **Step 2: Thực thi thật toàn bộ ca thành công & ca lỗi cho 4.1, 4.2, 4.3 qua `curl.exe` và trên trình duyệt React (`http://localhost:5173`)**
  - Kiểm tra tải lại trang (F5) dữ liệu đơn và lịch sử gia hạn trong MySQL vẫn giữ nguyên, Console trình duyệt không có lỗi đỏ, chức năng tạo đơn/chặn hết chỗ cũ vẫn chạy đúng.

- [ ] **Step 3: Ghi kết quả chạy thật nguyên văn, bảng phản biện 3 lỗi của `sample-agent.diff` (mục 4.4) và bằng chứng Git/Build vào `submission.md`**
  - Nạp lại `database/init.sql` gốc sau khi thu thập xong hoặc xác minh mọi lệnh ghi trong `submission.md` tái lập chính xác từ `init.sql` gốc.
  - Ghi `git log --oneline`, `git diff --stat <commit-đầu> HEAD`, `git status` và kết quả `npm run build`.

- [ ] **Step 4: Tạo Commit #6 và kiểm tra an toàn kho mã cuối cùng**
  - Commit: `git add submission.md; git commit -m "docs(submission): add real execution evidence, agent diff review, and git audit"`
  - Kiểm tra cuối: `git status` sạch (`nothing to commit, working tree clean`), `git log --oneline` có commit đầu là starter-kit nguyên bản + ≥ 5 commit tiến độ, không có `.env`, `build/`, `.gradle/`, `bin/`, `node_modules/` trong lịch sử Git.
