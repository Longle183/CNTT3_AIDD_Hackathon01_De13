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
  OPEN: "OPEN",
  QUIET: "QUIET",
  PRIVATE: "PRIVATE",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendTarget, setExtendTarget] = useState(null);
  const [extraDays, setExtraDays] = useState("1");
  const [historyPanel, setHistoryPanel] = useState(null);
  const [checkoutTarget, setCheckoutTarget] = useState(null);
  const [cardReturned, setCardReturned] = useState(true);
  const [reportMonth, setReportMonth] = useState("2026-11");
  const [monthlyReport, setMonthlyReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => {
        setZones(data.zones);
        if (data.zones.length > 0) {
          setForm((prev) => ({
            ...prev,
            zoneId: data.zones.some((z) => String(z.id) === String(prev.zoneId))
              ? prev.zoneId
              : String(data.zones[0].id),
          }));
        }
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm((prev) => ({
        ...INITIAL_FORM,
        zoneId: zones.length > 0 ? String(zones[0].id) : prev.zoneId,
      }));
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckIn(id) {
    try {
      const data = await checkInBooking(id);
      setBanner({ type: "ok", text: `Đã check-in đơn #${data.booking.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendForm(booking) {
    setExtendTarget(booking);
    setExtraDays("1");
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    const raw = extraDays.trim();
    const parsed = raw !== "" && !Number.isNaN(Number(raw)) ? Number(raw) : raw;
    try {
      const data = await extendBooking(extendTarget.id, parsed);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${data.booking.id} (+${parsed} ngày, phí ${money(data.fee)})`,
      });
      setExtendTarget(null);
      setHistoryPanel({ booking: data.booking, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(booking) {
    try {
      const data = await fetchExtensionHistory(booking.id);
      setHistoryPanel({ booking, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCheckoutForm(booking) {
    setCheckoutTarget(booking);
    setCardReturned(true);
  }

  async function handleCheckoutSubmit(event) {
    event.preventDefault();
    if (!checkoutTarget) return;
    try {
      const data = await checkoutBooking(checkoutTarget.id, cardReturned);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã trả chỗ đơn #${b.id} — Phí quá hạn: ${money(b.overstayFee)}, Phí thẻ: ${money(b.cardFee)}, Hoàn cọc: ${money(b.refundAmount)}, Thu thêm: ${money(b.extraCharge)}`,
      });
      setCheckoutTarget(null);
      await refreshList();
      if (monthlyReport) {
        const refreshedReport = await fetchMonthlyReport(monthlyReport.month);
        setMonthlyReport(refreshedReport);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleFetchReport(event) {
    event.preventDefault();
    try {
      const data = await fetchMonthlyReport(reportMonth);
      setMonthlyReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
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
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name} ({booking.zone?.zoneType})</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>
                  <div>{STATUS_LABELS[booking.status] || booking.status}</div>
                  {booking.status === "COMPLETED" && (
                    <div className="subtext">
                      Trả: {booking.checkoutDate} · Hoàn: {money(booking.refundAmount)}
                      {booking.extraCharge > 0 ? ` · Thu thêm: ${money(booking.extraCharge)}` : ""}
                    </div>
                  )}
                </td>
                <td>
                  <div className="action-group">
                    {booking.status === "RESERVED" && (
                      <button type="button" onClick={() => handleCheckIn(booking.id)}>
                        Check-in
                      </button>
                    )}
                    {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                      <button type="button" onClick={() => openExtendForm(booking)}>
                        Gia hạn
                      </button>
                    )}
                    {booking.status === "ACTIVE" && (
                      <button type="button" onClick={() => openCheckoutForm(booking)}>
                        Trả chỗ
                      </button>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(booking)}>
                      Lịch sử ({booking.extensionCount})
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {extendTarget && (
        <div className="card">
          <h3>Gia hạn đơn #{extendTarget.id} — {extendTarget.customerName}</h3>
          <div className="meta">
            Khu: {extendTarget.zone?.name} ({money(extendTarget.zone?.dailyRate)}/ngày) · Ngày kết thúc hiện tại: {extendTarget.endDate} · Đã gia hạn: {extendTarget.extensionCount}/3 lần
          </div>
          <form className="filter-row" onSubmit={handleExtendSubmit}>
            <input
              type="number"
              min="1"
              max="10"
              step="1"
              placeholder="Số ngày thêm (1-10)"
              value={extraDays}
              onChange={(e) => setExtraDays(e.target.value)}
            />
            <button type="submit">Xác nhận gia hạn</button>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {checkoutTarget && (
        <div className="card">
          <h3>Trả chỗ đơn #{checkoutTarget.id} — {checkoutTarget.customerName}</h3>
          <div className="meta">
            Khu: {checkoutTarget.zone?.name} ({money(checkoutTarget.zone?.dailyRate)}/ngày) · Hết kỳ: {checkoutTarget.endDate} · Tiền cọc: {money(checkoutTarget.deposit)}
          </div>
          <form className="filter-row" onSubmit={handleCheckoutSubmit}>
            <label className="radio-label">
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === true}
                onChange={() => setCardReturned(true)}
              />
              Đã trả thẻ (0 VND)
            </label>
            <label className="radio-label">
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === false}
                onChange={() => setCardReturned(false)}
              />
              Mất thẻ (phí 200.000 VND)
            </label>
            <button type="submit">Xác nhận trả chỗ</button>
            <button type="button" className="secondary" onClick={() => setCheckoutTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyPanel && (
        <div className="card">
          <div className="card-header">
            <h3>Lịch sử gia hạn đơn #{historyPanel.booking.id} — {historyPanel.booking.customerName}</h3>
            <button type="button" className="secondary" onClick={() => setHistoryPanel(null)}>
              Đóng
            </button>
          </div>
          {historyPanel.history.length === 0 ? (
            <div className="meta">Chưa có lịch sử gia hạn nào trong cơ sở dữ liệu.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Ngày gia hạn</th>
                  <th>Kết thúc trước</th>
                  <th>Kết thúc sau</th>
                  <th>Số ngày thêm</th>
                  <th>Phí gia hạn</th>
                </tr>
              </thead>
              <tbody>
                {historyPanel.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.extendedDate}</td>
                    <td>{item.previousEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>+{item.extraDays} ngày</td>
                    <td>{money(item.fee)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo doanh thu tháng theo loại khu</h3>
        <form className="filter-row" onSubmit={handleFetchReport}>
          <input
            type="month"
            value={reportMonth}
            onChange={(e) => setReportMonth(e.target.value)}
          />
          <button type="submit">Xem báo cáo</button>
        </form>
        {monthlyReport && (
          <table>
            <thead>
              <tr>
                <th>Loại khu</th>
                <th>Số đơn COMPLETED</th>
                <th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {monthlyReport.groups.map((row) => (
                <tr key={row.zoneType}>
                  <td>{row.zoneType}</td>
                  <td>{row.bookingCount}</td>
                  <td>{money(row.revenue)}</td>
                </tr>
              ))}
              <tr className="total-row">
                <td>Tổng cộng ({monthlyReport.month})</td>
                <td>{monthlyReport.totalBookings}</td>
                <td>{money(monthlyReport.totalRevenue)}</td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
