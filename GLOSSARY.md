# GLOSSARY.md – DeskHub Ubiquitous Domain Language

Từ điển thống nhất thuật ngữ nghiệp vụ giữa đề bài, đặc tả và tên định danh tiếng Anh trong mã nguồn.

| Thuật ngữ tiếng Anh | Thuật ngữ đề bài | Định nghĩa nghiệp vụ chính xác |
|---|---|---|
| `Zone` | Khu chỗ ngồi | Không gian cho thuê có `zoneType`, sức chứa `seatCount`, giá ngày `dailyRate` và tiền cọc `deposit`. |
| `ZoneType` | Loại khu | Phân loại khu cố định gồm 3 giá trị: `OPEN` (khu mở), `QUIET` (khu yên tĩnh), `PRIVATE` (phòng riêng). |
| `Booking` | Đơn thuê chỗ | Hợp đồng thuê 1 chỗ trong một `Zone` của một khách (`customerName`) từ `startDate` đến `endDate` (tính cả hai đầu). |
| `System Today` (`today`) | Ngày hiện tại hệ thống | Ngày mốc nghiệp vụ đọc từ `DESKHUB_TODAY` (`2026-12-15`), dùng cho mọi phép so sánh kỳ thuê, quá hạn và ngày trả chỗ. |
| `Holding Booking` | Đơn giữ chỗ | Đơn có trạng thái `RESERVED` (đã đặt) hoặc `ACTIVE` (đang ngồi). Đơn `COMPLETED` và `CANCELLED` không giữ chỗ. |
| `Zone Full` | Khu hết chỗ | Trạng thái một ngày cụ thể của một `Zone` khi số `Holding Booking` chứa ngày đó đạt tới `seatCount`. |
| `Check-in` | Nhận chỗ | Thao tác chuyển đơn từ `RESERVED` sang `ACTIVE` khi `today` nằm trong đoạn `[startDate, endDate]`. |
| `Extension` (`ExtensionLog`) | Gia hạn & Lịch sử gia hạn | Giao dịch cộng thêm `extraDays` (`1..10`) vào `endDate` của một `Holding Booking` chưa quá hạn, tối đa 3 lần/đơn, ghi lại một dòng `ExtensionLog` bền vững. |
| `Customer Held Days` | Quỹ ngày giữ chỗ của khách | Tổng số ngày (`endDate - startDate + 1`) của mọi `Holding Booking` có cùng `customerName` (so khớp chính xác). Trần tối đa khi gia hạn là `20` ngày. |
| `Extension Fee` | Phí gia hạn | Phí bậc thang của một lần gia hạn: 5 ngày thêm đầu tính `100%` `dailyRate`/ngày, từ ngày thêm thứ 6 tính `70%` `dailyRate`/ngày (làm tròn đồng). |
| `Checkout` | Trả chỗ | Thao tác kết thúc đơn `ACTIVE`, ghi `checkoutDate = today`, chuyển trạng thái sang `COMPLETED` và quyết toán tiền cọc. |
| `Overstay Days` / `Overstay Fee` | Số ngày quá hạn / Phí quá hạn | `overstayDays = max(0, today - endDate)`. `overstayFee = min(3, overstayDays) * dailyRate` (trần tính phí tối đa 3 ngày). |
| `Card Fee` | Phí mất thẻ | Khoản phạt `200.000 VND` khi `cardReturned == false`; bằng `0` khi `cardReturned == true`. |
| `Deposit Settlement` (`refundAmount`, `extraCharge`) | Quyết toán tiền cọc | Với `T = overstayFee + cardFee`: nếu `deposit >= T` thì hoàn `refundAmount = deposit - T` (`extraCharge = 0`); nếu `deposit < T` thì thu thêm `extraCharge = T - deposit` (`refundAmount = 0`). |
| `Completed Revenue` | Doanh thu đơn hoàn tất | Tổng tiền thu được của một đơn `COMPLETED`: `bookingFee + extensionFee + overstayFee + cardFee` (tính theo tháng của `checkoutDate`). |
