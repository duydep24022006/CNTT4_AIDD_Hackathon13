# AGENTS.md – Project Conventions & AI-Driven Workflow (DeskHub Booking)

## 1. AI-Driven Skill Orchestration (Superpowers + Matt Pocock Skills)

Dự án vận hành trên hai bộ skill bổ trợ nhau ở mức global, phân định một chủ sở hữu duy nhất cho mỗi pha để không trùng lặp chức năng:

| Pha công việc | Bộ skill phụ trách | Đầu ra bắt buộc |
|---|---|---|
| Khảo sát & Chốt quyết định | `superpowers:brainstorming` + `mattpocock-skills:grilling` / `domain-modeling` | Từ điển miền [GLOSSARY.md](GLOSSARY.md) & quyết định kiến trúc (ADR) |
| Đặc tả & Ranh giới Module | `mattpocock-skills:to-spec` + `codebase-design` + `writing-for-agents` | Đặc tả [docs/SPECIFICATION.md](docs/SPECIFICATION.md) & quy ước `AGENTS.md` |
| Lập kế hoạch thực thi | `superpowers:writing-plans` + `mattpocock-skills:to-tickets` | Kế hoạch chia bước nhỏ có lệnh kiểm [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) |
| Lập trình, TDD & Gỡ lỗi | `superpowers:executing-plans`, `test-driven-development`, `systematic-debugging` | Unit/Integration tests xanh + mã nguồn qua từng commit nhỏ |
| Nghiệm thu & Bàn giao | `superpowers:verification-before-completion` + `requesting-code-review` | Bằng chứng chạy thật trong [submission.md](submission.md) & kho Git sạch |

## 2. Quy ước kỹ thuật bắt buộc ( Kiểm chứng được )

1. **Nguồn thời gian hệ thống (`TODAY`)**:
   - Mọi logic kiểm tra ngày ở Backend bắt buộc gọi `BookingService.getToday()` (đọc từ `deskhub.today` / `DESKHUB_TODAY` trong `.env`).
   - Cấm gọi `LocalDate.now()`, `Instant.now()`, hoặc `CURDATE()` của MySQL cho nghiệp vụ. Giữ nguyên `DESKHUB_TODAY=2026-12-15` trong `.env`.
   - *Cách kiểm*: Grep `LocalDate.now` và `CURDATE` trong `deskhub-booking/backend/src/main` phải ra `0` kết quả.

2. **Không viết cứng dữ liệu mẫu (Zero Hardcoding)**:
   - Cấm viết cứng `id`, `customerName`, ngày cụ thể hay giá tiền của `init.sql` trong mã nguồn sản phẩm. Mọi tính toán phải đọc động từ thực thể `Zone` và `Booking` trong CSDL để chạy đúng khi giảng viên nạp bộ `init.sql` khác.
   - Không sửa tệp `deskhub-booking/database/init.sql`. Bảng mới (`extension_logs`) phải tự động khởi tạo qua JPA `@Entity` (`spring.jpa.hibernate.ddl-auto=update`) mỗi khi Backend bật lại sau lệnh nạp `init.sql`.
   - *Cách kiểm*: `git diff deskhub-booking/database/init.sql` rỗng; nạp lại `init.sql` rồi bật Backend thấy bảng `extension_logs` tự sinh trong `deskhub_db`.

3. **Ngôn ngữ đặt tên & Định dạng tiền tệ**:
   - Toàn bộ tên tệp, lớp, hàm, biến, bảng, cột, DTO và đường dẫn API mới viết bằng **tiếng Anh** theo chuẩn từ điển [GLOSSARY.md](GLOSSARY.md). Văn bản hiển thị trên giao diện React dùng tiếng Việt rõ nghĩa.
   - Mọi số tiền là số nguyên VND (`int` cho từng khoản đơn lẻ, `long` cho tổng doanh thu báo cáo), làm tròn đến đồng bằng `Math.round`. Tuyệt đối không sửa thuộc tính `dailyRate` trên thực thể JPA `Zone` đang được quản lý trong transaction.

4. **Chuẩn mã lỗi HTTP & Cấu trúc JSON**:
   - Mọi lỗi trả về đúng dạng `{ "error": "<thông điệp tiếng Anh rõ ràng>" }` thông qua `ApiException` và `GlobalExceptionHandler`.
   - Thứ tự ưu tiên kiểm tra cho các API thao tác trên một đơn (`/api/bookings/{id}/...`):
     1. Kiểm tra tồn tại đơn theo `id`: không có trong CSDL → **`404 Not Found`**.
     2. Kiểm tra khuôn dạng và kiểu dữ liệu đầu vào (`extraDays`, `cardReturned`, `zoneType`, `month`): thiếu, sai kiểu JSON, ngoài miền hợp lệ → **`400 Bad Request`**.
     3. Kiểm tra trạng thái đơn và bất biến nghiệp vụ (sai trạng thái, ngoài kỳ thuê, quá hạn, quá 3 lần gia hạn, vượt trần 20 ngày, khu hết chỗ) → **`409 Conflict`**.
   - Dùng `JsonNode` cho các trường cần kiểm kiểu JSON nghiêm ngặt (`extraDays` chỉ nhận JSON integer, `cardReturned` chỉ nhận JSON boolean `true`/`false`) để chặn Jackson tự động ép kiểu từ chuỗi hoặc số thập phân.

5. **Phạm vi tệp và An toàn kho Git**:
   - Cấm chỉnh sửa `sample-agent.diff` và `deskhub-booking/database/init.sql`.
   - Cấm đưa `.env`, `backend/build/`, `backend/.gradle/`, `backend/bin/`, `frontend/node_modules/`, `frontend/dist/` vào Git.
   - *Cách kiểm trước mỗi commit*:
     - Backend: `.\gradlew.bat test` trong `deskhub-booking/backend/` đạt `BUILD SUCCESSFUL`.
     - Frontend: `npm run build` trong `deskhub-booking/frontend/` đạt exit code `0`.
     - Git: `git status --short` không chứa tệp bí mật hay thư mục build; `git diff sample-agent.diff` rỗng.

## 3. Tài liệu tham chiếu (Context Pointers)

- Tra cứu thuật ngữ nghiệp vụ chuẩn: đọc [GLOSSARY.md](GLOSSARY.md).
- Tra cứu hợp đồng API, công thức tính phí, trường hợp biên, phạm vi không làm và quyết định mục 4.3: đọc [docs/SPECIFICATION.md](docs/SPECIFICATION.md).
- Tra cứu trình tự các bước triển khai, danh sách tệp được phép sửa và kịch bản kiểm chứng: đọc [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md).
