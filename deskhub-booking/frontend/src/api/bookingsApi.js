async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchZones() {
  return parseResponse(await fetch("/api/zones"));
}

export async function fetchBookings({ status = "", zoneType = "", q = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (zoneType) params.set("zoneType", zoneType);
  if (q) params.set("q", q);
  const query = params.toString();
  return parseResponse(await fetch(`/api/bookings${query ? `?${query}` : ""}`));
}

export async function createBooking(payload) {
  return parseResponse(
    await fetch("/api/bookings", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function checkInBooking(bookingId) {
  return parseResponse(
    await fetch(`/api/bookings/${bookingId}/checkin`, {
      method: "POST",
    })
  );
}

export async function extendBooking(bookingId, extraDays) {
  return parseResponse(
    await fetch(`/api/bookings/${bookingId}/extend`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ extraDays }),
    })
  );
}

export async function fetchExtensionHistory(bookingId) {
  return parseResponse(await fetch(`/api/bookings/${bookingId}/extensions`));
}

export async function checkoutBooking(bookingId, cardReturned) {
  return parseResponse(
    await fetch(`/api/bookings/${bookingId}/checkout`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ cardReturned }),
    })
  );
}

export async function fetchMonthlyReport(month) {
  const params = new URLSearchParams();
  if (month) params.set("month", month);
  const query = params.toString();
  return parseResponse(await fetch(`/api/reports/monthly${query ? `?${query}` : ""}`));
}
