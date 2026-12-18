package com.deskhub.service;

import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.MonthlyReportResponse;
import com.deskhub.dto.MonthlyReportResponse.ZoneGroupSummary;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.ExtensionLog;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ExtensionLogRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  public static final int MAX_EXTRA_DAYS = 10;
  public static final int MAX_EXTENSION_COUNT = 3;
  public static final int FULL_PRICE_EXTRA_DAYS = 5;
  public static final int MAX_CUSTOMER_HELD_DAYS = 20;
  public static final int MAX_OVERSTAY_BILLABLE_DAYS = 3;
  public static final int LOST_CARD_FEE = 200_000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);
  private static final List<ZoneType> REPORT_ZONE_TYPES = List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final ExtensionLogRepository extensionLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      ExtensionLogRepository extensionLogRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.extensionLogRepository = extensionLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  /** Calculates tiered extension fee without mutating Zone.dailyRate. */
  public static int calculateExtensionFee(int dailyRate, int extraDays) {
    int fullPriceDays = Math.min(extraDays, FULL_PRICE_EXTRA_DAYS);
    int discountedDays = Math.max(0, extraDays - FULL_PRICE_EXTRA_DAYS);
    int discountedRate = (int) Math.round(dailyRate * 0.7);
    return fullPriceDays * dailyRate + discountedDays * discountedRate;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }
    String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream().filter(b -> b.getZone().getZoneType() == targetZoneType).toList();
    }
    if (!normalizedKeyword.isEmpty()) {
      bookings = bookings.stream()
          .filter(b -> b.getCustomerName().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
          .toList();
    }
    return bookings;
  }

  private Booking findBookingOrThrow(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Booking checkInBooking(Long bookingId) {
    Booking booking = findBookingOrThrow(bookingId);
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed within the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  /** True when on at least one day of the period every seat of the zone is held by another booking. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> excludeBookingId == null || !excludeBookingId.equals(other.getId()))
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }

  public List<ExtensionLog> getExtensionHistory(Long bookingId) {
    findBookingOrThrow(bookingId);
    return extensionLogRepository.findByBookingIdOrderByIdAsc(bookingId);
  }

  @Transactional
  public Map<String, Object> extendBooking(Long bookingId, Integer extraDays) {
    Booking booking = findBookingOrThrow(bookingId);
    if (extraDays == null || extraDays < 1 || extraDays > MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    if (booking.getStatus() != BookingStatus.RESERVED && booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }
    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Overdue bookings cannot be extended; please check out");
    }
    if (booking.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "A booking can be extended at most 3 times");
    }

    LocalDate newEndDate = oldEndDate.plusDays(extraDays);
    int otherHeldDays = bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)
        .stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))
        .sum();
    int totalHeldDays = otherHeldDays + lengthOf(booking.getStartDate(), newEndDate);
    if (totalHeldDays > MAX_CUSTOMER_HELD_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer total held days across RESERVED and ACTIVE bookings cannot exceed 20");
    }

    Zone zone = booking.getZone();
    if (isZoneFull(zone, oldEndDate.plusDays(1), newEndDate, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "Zone has no available seat on one or more extended days");
    }

    int fee = calculateExtensionFee(zone.getDailyRate(), extraDays);
    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking savedBooking = bookingRepository.save(booking);

    ExtensionLog log = new ExtensionLog();
    log.setBookingId(booking.getId());
    log.setOldEndDate(oldEndDate);
    log.setNewEndDate(newEndDate);
    log.setExtraDays(extraDays);
    log.setFee(fee);
    log.setExtendedAt(today);
    extensionLogRepository.save(log);

    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(booking.getId());
    return Map.of("booking", savedBooking, "fee", fee, "history", history);
  }

  @Transactional
  public Booking checkoutBooking(Long bookingId, Boolean cardReturned) {
    Booking booking = findBookingOrThrow(bookingId);
    if (cardReturned == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned is required and must be true or false");
    }
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can be checked out");
    }

    LocalDate today = getToday();
    long rawOverstayDays = ChronoUnit.DAYS.between(booking.getEndDate(), today);
    int overstayDays = (int) Math.max(0L, rawOverstayDays);
    int billableOverstayDays = Math.min(MAX_OVERSTAY_BILLABLE_DAYS, overstayDays);
    int overstayFee = billableOverstayDays * booking.getZone().getDailyRate();
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;
    int totalDeduction = overstayFee + cardFee;
    int deposit = booking.getDeposit();

    int refundAmount = deposit >= totalDeduction ? deposit - totalDeduction : 0;
    int extraCharge = deposit < totalDeduction ? totalDeduction - deposit : 0;

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }

  public MonthlyReportResponse getMonthlyReport(String monthParam) {
    if (monthParam == null || !monthParam.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must match YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(monthParam);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    List<Booking> completedInMonth = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
        .filter(b -> b.getCheckoutDate() != null && YearMonth.from(b.getCheckoutDate()).equals(targetMonth))
        .toList();

    List<ZoneGroupSummary> groups = new ArrayList<>(REPORT_ZONE_TYPES.size());
    int totalBookings = 0;
    long totalRevenue = 0L;

    for (ZoneType type : REPORT_ZONE_TYPES) {
      List<Booking> matching = completedInMonth.stream()
          .filter(b -> b.getZone().getZoneType() == type)
          .toList();
      int count = matching.size();
      long revenue = matching.stream()
          .mapToLong(b -> (long) b.getBookingFee() + b.getExtensionFee() + b.getOverstayFee() + b.getCardFee())
          .sum();
      groups.add(new ZoneGroupSummary(type, count, revenue));
      totalBookings += count;
      totalRevenue += revenue;
    }

    return new MonthlyReportResponse(monthParam, groups, totalBookings, totalRevenue);
  }
}
