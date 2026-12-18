import { useEffect, useState } from "react";
import {
  checkInBooking,
  checkoutBooking,
  createBooking,
  extendBooking,
  fetchBookings,
  fetchExtensionHistory,
  fetchHealth,
  fetchMonthlyReport,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const ZONE_TYPE_LABELS = {
  OPEN: "Khu mở (OPEN)",
  QUIET: "Khu yên tĩnh (QUIET)",
  PRIVATE: "Phòng riêng (PRIVATE)",
};

const HISTORY_STORAGE_KEY = "deskhub_selected_history_id";

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);

  const [extendTarget, setExtendTarget] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");

  const [checkoutTarget, setCheckoutTarget] = useState(null);
  const [cardReturnedInput, setCardReturnedInput] = useState(true);

  const [historyBookingId, setHistoryBookingId] = useState(() => {
    const saved = window.sessionStorage.getItem(HISTORY_STORAGE_KEY);
    return saved ? Number(saved) : null;
  });
  const [historyLogs, setHistoryLogs] = useState([]);

  const [reportMonth, setReportMonth] = useState("2026-11");
  const [reportData, setReportData] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([
        fetchHealth(),
        fetchBookings(nextFilters),
      ]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadHistory(bookingId, silent = false) {
    try {
      const data = await fetchExtensionHistory(bookingId);
      setHistoryBookingId(bookingId);
      setHistoryLogs(data.history || []);
      window.sessionStorage.setItem(HISTORY_STORAGE_KEY, String(bookingId));
    } catch (err) {
      if (silent) {
        setHistoryBookingId(null);
        setHistoryLogs([]);
        window.sessionStorage.removeItem(HISTORY_STORAGE_KEY);
      } else {
        setBanner({ type: "err", text: err.message });
      }
    }
  }

  async function loadReport(targetMonth = reportMonth, silent = false) {
    try {
      const data = await fetchMonthlyReport(targetMonth);
      setReportData(data);
    } catch (err) {
      setReportData(null);
      if (!silent) {
        setBanner({ type: "err", text: err.message });
      }
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    loadReport("2026-11", true);
    if (historyBookingId) {
      loadHistory(historyBookingId, true);
    }
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(booking) {
    try {
      const data = await checkInBooking(booking.id);
      setBanner({
        type: "ok",
        text: `Check-in thành công đơn #${data.booking.id} (${data.booking.customerName})`,
      });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendPanel(booking) {
    setCheckoutTarget(null);
    setExtendTarget(booking);
    setExtraDaysInput("1");
    loadHistory(booking.id, true);
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    const parsedDays =
      extraDaysInput.trim() === "" ? null : Number(extraDaysInput);
    try {
      const data = await extendBooking(extendTarget.id, parsedDays);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${data.booking.id} đến ${data.booking.endDate} · Phí lần này: ${money(data.fee)}`,
      });
      setExtendTarget(data.booking);
      setHistoryBookingId(data.booking.id);
      setHistoryLogs(data.history || []);
      window.sessionStorage.setItem(HISTORY_STORAGE_KEY, String(data.booking.id));
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCheckoutPanel(booking) {
    setExtendTarget(null);
    setCheckoutTarget(booking);
    setCardReturnedInput(true);
  }

  async function handleCheckoutSubmit(event) {
    event.preventDefault();
    if (!checkoutTarget) return;
    try {
      const data = await checkoutBooking(checkoutTarget.id, cardReturnedInput);
      const b = data.booking;
      const settlementText =
        b.extraCharge > 0
          ? `Thu thêm: ${money(b.extraCharge)}`
          : `Hoàn cọc: ${money(b.refundAmount)}`;
      setBanner({
        type: "ok",
        text: `Đã trả chỗ đơn #${b.id} · Phí quá hạn: ${money(b.overstayFee)} · Phí thẻ: ${money(b.cardFee)} · ${settlementText}`,
      });
      setCheckoutTarget(null);
      await refreshList();
      if (reportMonth) {
        loadReport(reportMonth, true);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function closeHistoryPanel() {
    setHistoryBookingId(null);
    setHistoryLogs([]);
    window.sessionStorage.removeItem(HISTORY_STORAGE_KEY);
  }

  async function handleReportSubmit(event) {
    event.preventDefault();
    await loadReport(reportMonth, false);
  }

  const selectedHistoryBooking = bookings.find((b) => b.id === historyBookingId);

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">
        Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: <strong>{today}</strong>
      </div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select
            value={form.zoneId}
            onChange={(e) => setForm({ ...form, zoneId: e.target.value })}
          >
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={form.startDate}
              onChange={(e) => setForm({ ...form, startDate: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={form.endDate}
              onChange={(e) => setForm({ ...form, endDate: e.target.value })}
            />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      {extendTarget && (
        <div className="card action-panel">
          <div className="panel-header">
            <h3>
              Gia hạn đơn #{extendTarget.id} – {extendTarget.customerName} (
              {extendTarget.zone?.name})
            </h3>
            <button
              type="button"
              className="secondary"
              onClick={() => setExtendTarget(null)}
            >
              Đóng
            </button>
          </div>
          <div className="panel-note">
            Kỳ hiện tại: <strong>{extendTarget.startDate}</strong> →{" "}
            <strong>{extendTarget.endDate}</strong> · Đã gia hạn:{" "}
            <strong>{extendTarget.extensionCount}/3</strong> lần · Giá khu:{" "}
            <strong>{money(extendTarget.zone?.dailyRate)}/ngày</strong> (5 ngày
            đầu 100%, từ ngày thứ 6 tính 70%)
          </div>
          <form className="inline-form" onSubmit={handleExtendSubmit}>
            <label>
              Số ngày thêm (1–10):{" "}
              <input
                type="number"
                min="1"
                max="10"
                step="1"
                value={extraDaysInput}
                onChange={(e) => setExtraDaysInput(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận gia hạn</button>
          </form>
        </div>
      )}

      {checkoutTarget && (
        <div className="card action-panel">
          <div className="panel-header">
            <h3>
              Trả chỗ & Quyết toán cọc đơn #{checkoutTarget.id} –{" "}
              {checkoutTarget.customerName}
            </h3>
            <button
              type="button"
              className="secondary"
              onClick={() => setCheckoutTarget(null)}
            >
              Đóng
            </button>
          </div>
          <div className="panel-note">
            Hạn kết thúc: <strong>{checkoutTarget.endDate}</strong> · Ngày trả:{" "}
            <strong>{today}</strong> · Tiền cọc:{" "}
            <strong>{money(checkoutTarget.deposit)}</strong>
          </div>
          <form className="inline-form" onSubmit={handleCheckoutSubmit}>
            <label className="radio-label">
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturnedInput === true}
                onChange={() => setCardReturnedInput(true)}
              />{" "}
              Khách đã trả thẻ (0 VND)
            </label>
            <label className="radio-label">
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturnedInput === false}
                onChange={() => setCardReturnedInput(false)}
              />{" "}
              Mất thẻ ra vào (+200.000 VND)
            </label>
            <button type="submit">Xác nhận trả chỗ</button>
          </form>
        </div>
      )}

      {historyBookingId && (
        <div className="card action-panel">
          <div className="panel-header">
            <h3>
              Lịch sử gia hạn đơn #{historyBookingId}
              {selectedHistoryBooking
                ? ` – ${selectedHistoryBooking.customerName}`
                : ""}
            </h3>
            <button
              type="button"
              className="secondary"
              onClick={closeHistoryPanel}
            >
              Ẩn lịch sử
            </button>
          </div>
          {historyLogs.length === 0 ? (
            <div className="empty-text">
              Đơn #{historyBookingId} chưa có bản ghi lịch sử gia hạn nào trong
              MySQL.
            </div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Hạn kết thúc cũ</th>
                  <th>Hạn kết thúc mới</th>
                  <th>Số ngày thêm</th>
                  <th>Phí gia hạn</th>
                  <th>Ngày gia hạn</th>
                </tr>
              </thead>
              <tbody>
                {historyLogs.map((item, idx) => (
                  <tr key={item.id}>
                    <td>#{idx + 1}</td>
                    <td>{item.oldEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>+{item.extraDays} ngày</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.extendedAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Danh sách đơn thuê chỗ</h3>
        <div className="filter-row">
          <select
            aria-label="Lọc trạng thái"
            value={filters.status}
            onChange={(e) => changeFilter("status", e.target.value)}
          >
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>

          <select
            aria-label="Lọc loại khu"
            value={filters.zoneType}
            onChange={(e) => changeFilter("zoneType", e.target.value)}
          >
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>

          <input
            placeholder="Tìm tên khách"
            value={filters.q}
            onChange={(e) => changeFilter("q", e.target.value)}
          />
        </div>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Khu</th>
              <th>Khách</th>
              <th>Thời gian</th>
              <th>Tiền thuê</th>
              <th>Cọc & Quyết toán</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>
                  <div>{booking.zone?.name}</div>
                  <div className="sub-text">{booking.zone?.zoneType}</div>
                </td>
                <td>{booking.customerName}</td>
                <td>
                  <div>
                    {booking.startDate} → {booking.endDate}
                  </div>
                  {booking.extensionCount > 0 && (
                    <div className="sub-text">
                      Đã gia hạn {booking.extensionCount} lần (+
                      {money(booking.extensionFee)})
                    </div>
                  )}
                </td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>
                  <div>Cọc: {money(booking.deposit)}</div>
                  {booking.status === "COMPLETED" && (
                    <div className="sub-text">
                      Trả: {booking.checkoutDate} · Quá hạn:{" "}
                      {money(booking.overstayFee)} · Thẻ:{" "}
                      {money(booking.cardFee)} ·{" "}
                      {booking.extraCharge > 0
                        ? `Thu thêm: ${money(booking.extraCharge)}`
                        : `Hoàn: ${money(booking.refundAmount)}`}
                    </div>
                  )}
                </td>
                <td>
                  <span className={`badge status-${booking.status.toLowerCase()}`}>
                    {STATUS_LABELS[booking.status] || booking.status}
                  </span>
                </td>
                <td>
                  <div className="action-buttons">
                    {booking.status === "RESERVED" && (
                      <button
                        type="button"
                        onClick={() => handleCheckIn(booking)}
                      >
                        Check-in
                      </button>
                    )}
                    {(booking.status === "RESERVED" ||
                      booking.status === "ACTIVE") && (
                      <button
                        type="button"
                        className="btn-accent"
                        onClick={() => openExtendPanel(booking)}
                      >
                        Gia hạn
                      </button>
                    )}
                    {booking.status === "ACTIVE" && (
                      <button
                        type="button"
                        className="btn-warn"
                        onClick={() => openCheckoutPanel(booking)}
                      >
                        Trả chỗ
                      </button>
                    )}
                    <button
                      type="button"
                      className="secondary"
                      onClick={() => loadHistory(booking.id)}
                    >
                      Lịch sử ({booking.extensionCount})
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo doanh thu tháng theo loại khu</h3>
        <form className="inline-form" onSubmit={handleReportSubmit}>
          <label>
            Chọn tháng (YYYY-MM):{" "}
            <input
              type="month"
              value={reportMonth}
              onChange={(e) => setReportMonth(e.target.value)}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>

        {reportData && (
          <table className="report-table">
            <thead>
              <tr>
                <th>Loại khu</th>
                <th>Số đơn hoàn tất (COMPLETED)</th>
                <th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {reportData.groups.map((group) => (
                <tr key={group.zoneType}>
                  <td>{ZONE_TYPE_LABELS[group.zoneType] || group.zoneType}</td>
                  <td>{group.bookingCount} đơn</td>
                  <td>{money(group.revenue)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr className="report-total">
                <td>Tổng cộng ({reportData.month})</td>
                <td>{reportData.totalBookings} đơn</td>
                <td>{money(reportData.totalRevenue)}</td>
              </tr>
            </tfoot>
          </table>
        )}
      </div>
    </div>
  );
}
