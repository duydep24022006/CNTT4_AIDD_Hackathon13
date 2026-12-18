package com.deskhub;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.controller.BookingController;
import com.deskhub.controller.ReportController;
import com.deskhub.exception.GlobalExceptionHandler;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.ExtensionLog;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ExtensionLogRepository;
import com.deskhub.repository.ZoneRepository;
import com.deskhub.service.BookingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class BookingFeatureTests {

  private static final String TODAY = "2026-12-15";

  private Map<Long, Zone> zoneStore;
  private Map<Long, Booking> bookingStore;
  private List<ExtensionLog> extensionStore;
  private long bookingSeq;
  private long extensionSeq;
  private BookingRepository bookingRepository;
  private ZoneRepository zoneRepository;
  private ExtensionLogRepository extensionLogRepository;
  private BookingService bookingService;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    zoneStore = new LinkedHashMap<>();
    bookingStore = new LinkedHashMap<>();
    extensionStore = new ArrayList<>();
    bookingSeq = 100L;
    extensionSeq = 0L;

    Zone z1 = makeZone(1L, "Open Hall A", ZoneType.OPEN, 4, 120_000, 300_000);
    Zone z2 = makeZone(2L, "Open Hall B", ZoneType.OPEN, 3, 100_000, 200_000);
    Zone z3 = makeZone(3L, "Quiet Room 1", ZoneType.QUIET, 2, 150_000, 400_000);
    Zone z4 = makeZone(4L, "Quiet Room 2", ZoneType.QUIET, 2, 180_000, 500_000);
    Zone z5 = makeZone(5L, "Private Booth 1", ZoneType.PRIVATE, 1, 300_000, 800_000);
    Zone z6 = makeZone(6L, "Private Booth 2", ZoneType.PRIVATE, 1, 250_000, 600_000);

    seedBooking(1L, z1, "Nguyen Minh Anh", "2026-12-15", "2026-12-19", 600_000, 300_000, BookingStatus.RESERVED);
    seedBooking(3L, z5, "Pham Gia Huy", "2026-12-10", "2026-12-16", 2_100_000, 800_000, BookingStatus.ACTIVE);
    seedBooking(4L, z5, "Le Thu Ha", "2026-12-18", "2026-12-22", 1_500_000, 800_000, BookingStatus.RESERVED);
    seedBooking(5L, z2, "Vo Lan Chi", "2026-12-08", "2026-12-14", 700_000, 200_000, BookingStatus.ACTIVE);
    seedBooking(6L, z4, "Hoang Duc Anh", "2026-12-01", "2026-12-10", 1_800_000, 500_000, BookingStatus.ACTIVE);
    seedBooking(7L, z1, "Nguyen Minh Anh", "2026-12-22", "2026-12-31", 1_200_000, 300_000, BookingStatus.RESERVED);
    seedBooking(8L, z3, "Bui Thanh Mai", "2026-12-12", "2026-12-15", 600_000, 400_000, BookingStatus.ACTIVE);
    Booking b9 = seedBooking(9L, z6, "Dang Quang Vinh", "2026-12-11", "2026-12-18", 750_000, 600_000, BookingStatus.ACTIVE);
    b9.setExtensionCount(3);
    b9.setExtensionFee(1_250_000);
    seedBooking(10L, z2, "Ngo Bao Chau", "2026-12-14", "2026-12-20", 700_000, 200_000, BookingStatus.ACTIVE);
    seedBooking(11L, z4, "Ly Hoang Yen", "2026-12-16", "2026-12-19", 720_000, 500_000, BookingStatus.RESERVED);
    seedBooking(12L, z4, "Ly Hoang Yen", "2026-12-20", "2026-12-31", 2_160_000, 500_000, BookingStatus.CANCELLED);
    Booking b13 = seedBooking(13L, z3, "Mai Phuong Thao", "2026-11-02", "2026-11-06", 750_000, 400_000, BookingStatus.COMPLETED);
    b13.setRefundAmount(400_000);
    b13.setCheckoutDate(LocalDate.parse("2026-11-06"));
    Booking b14 = seedBooking(14L, z5, "Cao Minh Tri", "2026-11-10", "2026-11-14", 1_500_000, 800_000, BookingStatus.COMPLETED);
    b14.setOverstayFee(600_000);
    b14.setRefundAmount(200_000);
    b14.setCheckoutDate(LocalDate.parse("2026-11-16"));
    Booking b15 = seedBooking(15L, z1, "Phan Ngoc Han", "2026-11-20", "2026-11-26", 480_000, 300_000, BookingStatus.COMPLETED);
    b15.setExtensionCount(1);
    b15.setExtensionFee(360_000);
    b15.setCardFee(200_000);
    b15.setRefundAmount(100_000);
    b15.setCheckoutDate(LocalDate.parse("2026-11-26"));
    Booking b17 = seedBooking(17L, z6, "Kieu Anh Tuan", "2026-12-02", "2026-12-06", 1_250_000, 600_000, BookingStatus.COMPLETED);
    b17.setOverstayFee(750_000);
    b17.setExtraCharge(150_000);
    b17.setCheckoutDate(LocalDate.parse("2026-12-10"));
    seedBooking(21L, z1, "Tran Quoc Bao", "2026-12-09", "2026-12-13", 600_000, 300_000, BookingStatus.RESERVED);
    Booking b22 = seedBooking(22L, z2, "Bui Thanh Mai", "2026-11-16", "2026-11-18", 300_000, 200_000, BookingStatus.COMPLETED);
    b22.setRefundAmount(200_000);
    b22.setCheckoutDate(LocalDate.parse("2026-11-18"));

    zoneRepository = createZoneRepo();
    bookingRepository = createBookingRepo();
    extensionLogRepository = createExtensionLogRepo();
    bookingService = new BookingService(bookingRepository, zoneRepository, extensionLogRepository, TODAY);
    BookingController bookingController = new BookingController(bookingService);
    ReportController reportController = new ReportController(bookingService);
    ObjectMapper objectMapper = JsonMapper.builder()
        .findAndAddModules()
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .build();
    mockMvc = MockMvcBuilders.standaloneSetup(bookingController, reportController)
        .setControllerAdvice(new GlobalExceptionHandler())
        .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
        .build();
  }

  private Zone makeZone(Long id, String name, ZoneType type, int seats, int rate, int deposit) {
    Zone z = new Zone();
    z.setId(id);
    z.setName(name);
    z.setZoneType(type);
    z.setSeatCount(seats);
    z.setDailyRate(rate);
    z.setDeposit(deposit);
    zoneStore.put(id, z);
    return z;
  }

  private Booking seedBooking(
      Long id, Zone zone, String customer, String start, String end, int fee, int deposit, BookingStatus status) {
    Booking b = new Booking();
    b.setId(id);
    b.setZone(zone);
    b.setCustomerName(customer);
    b.setStartDate(LocalDate.parse(start));
    b.setEndDate(LocalDate.parse(end));
    b.setBookingFee(fee);
    b.setDeposit(deposit);
    b.setStatus(status);
    bookingStore.put(id, b);
    return b;
  }

  @SuppressWarnings("unchecked")
  private ZoneRepository createZoneRepo() {
    return (ZoneRepository) Proxy.newProxyInstance(
        ZoneRepository.class.getClassLoader(),
        new Class<?>[] {ZoneRepository.class},
        (proxy, method, args) -> switch (method.getName()) {
          case "findById" -> Optional.ofNullable(zoneStore.get((Long) args[0]));
          case "findAllByOrderByIdAsc" -> zoneStore.values().stream()
              .sorted(Comparator.comparing(Zone::getId))
              .toList();
          default -> throw new UnsupportedOperationException(method.getName());
        });
  }

  private ExtensionLogRepository createExtensionLogRepo() {
    return (ExtensionLogRepository) Proxy.newProxyInstance(
        ExtensionLogRepository.class.getClassLoader(),
        new Class<?>[] {ExtensionLogRepository.class},
        (proxy, method, args) -> switch (method.getName()) {
          case "findByBookingIdOrderByIdAsc" -> {
            Long bookingId = (Long) args[0];
            yield extensionStore.stream()
                .filter(log -> log.getBookingId().equals(bookingId))
                .sorted(Comparator.comparing(ExtensionLog::getId))
                .toList();
          }
          case "save" -> {
            ExtensionLog log = (ExtensionLog) args[0];
            if (log.getId() == null) {
              log.setId(++extensionSeq);
            }
            extensionStore.add(log);
            yield log;
          }
          default -> throw new UnsupportedOperationException(method.getName());
        });
  }

  @SuppressWarnings("unchecked")
  private BookingRepository createBookingRepo() {
    return (BookingRepository) Proxy.newProxyInstance(
        BookingRepository.class.getClassLoader(),
        new Class<?>[] {BookingRepository.class},
        (proxy, method, args) -> switch (method.getName()) {
          case "findById" -> Optional.ofNullable(bookingStore.get((Long) args[0]));
          case "findAllByOrderByIdAsc" -> bookingStore.values().stream()
              .sorted(Comparator.comparing(Booking::getId))
              .toList();
          case "findByZoneIdAndStatusIn" -> {
            Long zoneId = (Long) args[0];
            List<BookingStatus> statuses = (List<BookingStatus>) args[1];
            yield bookingStore.values().stream()
                .filter(b -> b.getZone().getId().equals(zoneId) && statuses.contains(b.getStatus()))
                .toList();
          }
          case "findByCustomerNameAndStatusIn" -> {
            String customerName = (String) args[0];
            List<BookingStatus> statuses = (List<BookingStatus>) args[1];
            yield bookingStore.values().stream()
                .filter(b -> b.getCustomerName().equals(customerName) && statuses.contains(b.getStatus()))
                .toList();
          }
          case "save" -> {
            Booking b = (Booking) args[0];
            if (b.getId() == null) {
              b.setId(++bookingSeq);
            }
            bookingStore.put(b.getId(), b);
            yield b;
          }
          default -> throw new UnsupportedOperationException(method.getName());
        });
  }

  // --- 4.1 Customer Search, ZoneType Filter, and Check-in ---

  @Test
  void searchTrimsSpacesAndMatchesCaseInsensitively() throws Exception {
    mockMvc.perform(get("/api/bookings").param("q", "bui"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[*].id", contains(8, 22)));

    mockMvc.perform(get("/api/bookings").param("q", "  Ly "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[*].id", contains(11, 12)));
  }

  @Test
  void whitespaceOnlyKeywordReturnsAllBookingsAndCombinesWithStatus() throws Exception {
    mockMvc.perform(get("/api/bookings").param("q", "   "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings", hasSize(bookingStore.size())));

    mockMvc.perform(get("/api/bookings").param("q", "  bui ").param("status", "ACTIVE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[*].id", contains(8)));
  }

  @Test
  void filtersByZoneTypeCombinedWithStatusAndRejectsInvalidZoneType() throws Exception {
    mockMvc.perform(get("/api/bookings").param("zoneType", "QUIET").param("status", "ACTIVE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[*].id", contains(6, 8)));

    mockMvc.perform(get("/api/bookings").param("zoneType", "VIP"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error", notNullValue()));
  }

  @Test
  void checkInTransitionsReservedBookingWithinPeriodToActive() throws Exception {
    mockMvc.perform(post("/api/bookings/1/checkin").contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.id", is(1)))
        .andExpect(jsonPath("$.booking.status", is("ACTIVE")));
  }

  @Test
  void checkInRejectsMissingWrongStatusFutureOrExpiredBookings() throws Exception {
    mockMvc.perform(post("/api/bookings/999/checkin"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error", notNullValue()));

    // #3 is already ACTIVE
    mockMvc.perform(post("/api/bookings/3/checkin"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error", notNullValue()));

    // #4 starts 2026-12-18 (future)
    mockMvc.perform(post("/api/bookings/4/checkin"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error", notNullValue()));

    // #21 ended 2026-12-13 (expired)
    mockMvc.perform(post("/api/bookings/21/checkin"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error", notNullValue()));
  }

  // --- 4.2 Booking Extension, Tiered Fee, 20-Day Limit, History & ADR-0001 ---

  @Test
  void extendCalculatesTieredFeePreservesZoneDailyRateAndPersistsHistory() throws Exception {
    // #10 (Open Hall B, dailyRate=100_000, 2026-12-14..2026-12-20 = 7 days) + 8 days => 5*100k + 3*70k = 710_000
    mockMvc.perform(post("/api/bookings/10/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 8}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(710_000)))
        .andExpect(jsonPath("$.booking.endDate", is("2026-12-28")))
        .andExpect(jsonPath("$.booking.extensionCount", is(1)))
        .andExpect(jsonPath("$.booking.extensionFee", is(710_000)))
        .andExpect(jsonPath("$.history", hasSize(1)))
        .andExpect(jsonPath("$.history[0].oldEndDate", is("2026-12-20")))
        .andExpect(jsonPath("$.history[0].newEndDate", is("2026-12-28")))
        .andExpect(jsonPath("$.history[0].extraDays", is(8)))
        .andExpect(jsonPath("$.history[0].fee", is(710_000)))
        .andExpect(jsonPath("$.history[0].extendedAt", is("2026-12-15")));

    // Zone dailyRate must remain 100_000!
    org.junit.jupiter.api.Assertions.assertEquals(100_000, zoneStore.get(2L).getDailyRate());

    // History endpoint returns persisted history
    mockMvc.perform(get("/api/bookings/10/extensions"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history", hasSize(1)))
        .andExpect(jsonPath("$.history[0].fee", is(710_000)));
  }

  @Test
  void extendAllowsEndDateEqualTodayAndEnforces20DayCustomerHeldLimitIgnoringCancelledAndCompleted() throws Exception {
    // #8 ends today (2026-12-15, 4 days), customer Bui Thanh Mai also has #22 COMPLETED (3 days) -> +3 days (450_000) succeeds
    mockMvc.perform(post("/api/bookings/8/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 3}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(450_000)))
        .andExpect(jsonPath("$.booking.endDate", is("2026-12-18")));

    // Nguyen Minh Anh: #1 (5 days) + #7 (10 days). #1 + 6 days => 21 days -> 409; #1 + 5 days => 20 days -> 200
    mockMvc.perform(post("/api/bookings/1/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 6}"))
        .andExpect(status().isConflict());

    mockMvc.perform(post("/api/bookings/1/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 5}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.endDate", is("2026-12-24")))
        .andExpect(jsonPath("$.fee", is(600_000)));

    // Ly Hoang Yen: #11 (4 days RESERVED) + #12 (12 days CANCELLED). #11 + 8 days => 12 days -> 200
    mockMvc.perform(post("/api/bookings/11/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 8}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(5 * 180_000 + 3 * 126_000)));
  }

  @Test
  void extendValidatesStrictInputsNotFoundOverdueMaxCountAndZoneCapacityRule() throws Exception {
    // 404 when booking does not exist
    mockMvc.perform(post("/api/bookings/999/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 2}"))
        .andExpect(status().isNotFound());

    // 400 for missing, string, decimal, boolean, <1, >10
    for (String badBody : List.of("{}", "{\"extraDays\": \"3\"}", "{\"extraDays\": 2.5}", "{\"extraDays\": true}", "{\"extraDays\": 0}", "{\"extraDays\": 11}")) {
      mockMvc.perform(post("/api/bookings/8/extend")
              .contentType(MediaType.APPLICATION_JSON)
              .content(badBody))
          .andExpect(status().isBadRequest());
    }

    // 409 for CANCELLED (#12), COMPLETED (#22), overdue (#5 ended 12-14), and 4th extension (#9 count=3)
    for (long conflictId : List.of(12L, 22L, 5L, 9L)) {
      mockMvc.perform(post("/api/bookings/" + conflictId + "/extend")
              .contentType(MediaType.APPLICATION_JSON)
              .content("{\"extraDays\": 1}"))
          .andExpect(status().isConflict());
    }

    // ADR-0001: #3 in Private Booth 1 (1 seat, ends 12-16) vs #4 (12-18..12-22). +2 days hits 12-18 -> 409; +1 day (12-17) -> 200
    mockMvc.perform(post("/api/bookings/3/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 2}"))
        .andExpect(status().isConflict());

    mockMvc.perform(post("/api/bookings/3/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 1}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.endDate", is("2026-12-17")))
        .andExpect(jsonPath("$.fee", is(300_000)));
  }

  // --- 4.3 Checkout Deposit Settlement & Monthly Report by Zone Type ---

  @Test
  void checkoutSettlesOverdue1To3DaysOverdueCapLostCardAndEarlyCheckout() throws Exception {
    // #5: overdue 1 day (ended 12-14, rate 100k, deposit 200k), cardReturned=true -> overstay=100k, refund=100k, extra=0
    mockMvc.perform(post("/api/bookings/5/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status", is("COMPLETED")))
        .andExpect(jsonPath("$.booking.checkoutDate", is("2026-12-15")))
        .andExpect(jsonPath("$.booking.overstayFee", is(100_000)))
        .andExpect(jsonPath("$.booking.cardFee", is(0)))
        .andExpect(jsonPath("$.booking.refundAmount", is(100_000)))
        .andExpect(jsonPath("$.booking.extraCharge", is(0)));

    // #6: overdue 5 days -> capped at 3 days (rate 180k -> 540k), cardReturned=false (200k), deposit=500k -> extraCharge=240k
    mockMvc.perform(post("/api/bookings/6/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status", is("COMPLETED")))
        .andExpect(jsonPath("$.booking.overstayFee", is(540_000)))
        .andExpect(jsonPath("$.booking.cardFee", is(200_000)))
        .andExpect(jsonPath("$.booking.refundAmount", is(0)))
        .andExpect(jsonPath("$.booking.extraCharge", is(240_000)));

    // #8: on-time (ends 12-15, deposit 400k), lost card -> overstay=0, cardFee=200k, refund=200k
    mockMvc.perform(post("/api/bookings/8/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.overstayFee", is(0)))
        .andExpect(jsonPath("$.booking.cardFee", is(200_000)))
        .andExpect(jsonPath("$.booking.refundAmount", is(200_000)))
        .andExpect(jsonPath("$.booking.extraCharge", is(0)));

    // #3: early checkout (ends 12-16, deposit 800k, bookingFee 2_100_000), cardReturned=true -> full deposit refund, bookingFee kept
    mockMvc.perform(post("/api/bookings/3/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.bookingFee", is(2_100_000)))
        .andExpect(jsonPath("$.booking.overstayFee", is(0)))
        .andExpect(jsonPath("$.booking.refundAmount", is(800_000)));

    // Completed booking #5 cannot check in, extend, or check out again -> 409
    mockMvc.perform(post("/api/bookings/5/checkin")).andExpect(status().isConflict());
    mockMvc.perform(post("/api/bookings/5/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 1}"))
        .andExpect(status().isConflict());
    mockMvc.perform(post("/api/bookings/5/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": true}"))
        .andExpect(status().isConflict());
  }

  @Test
  void checkoutRejectsMissingBookingInvalidCardReturnedAndNonActiveStatus() throws Exception {
    mockMvc.perform(post("/api/bookings/999/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": true}"))
        .andExpect(status().isNotFound());

    for (String badPayload : List.of("{}", "{\"cardReturned\": null}", "{\"cardReturned\": \"abc\"}", "{\"cardReturned\": \"true\"}", "{\"cardReturned\": 1}")) {
      mockMvc.perform(post("/api/bookings/5/checkout")
              .contentType(MediaType.APPLICATION_JSON)
              .content(badPayload))
          .andExpect(status().isBadRequest());
    }

    // #1 is RESERVED (not checked in yet) -> 409
    mockMvc.perform(post("/api/bookings/1/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": true}"))
        .andExpect(status().isConflict());
  }

  @Test
  void monthlyReportAggregatesCompletedBookingsByCheckoutMonthAndValidatesMonthFormat() throws Exception {
    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-11"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.month", is("2026-11")))
        .andExpect(jsonPath("$.groups", hasSize(3)))
        .andExpect(jsonPath("$.groups[0].zoneType", is("OPEN")))
        .andExpect(jsonPath("$.groups[0].bookingCount", is(2)))
        .andExpect(jsonPath("$.groups[0].revenue", is(1_340_000)))
        .andExpect(jsonPath("$.groups[1].zoneType", is("QUIET")))
        .andExpect(jsonPath("$.groups[1].bookingCount", is(1)))
        .andExpect(jsonPath("$.groups[1].revenue", is(750_000)))
        .andExpect(jsonPath("$.groups[2].zoneType", is("PRIVATE")))
        .andExpect(jsonPath("$.groups[2].bookingCount", is(1)))
        .andExpect(jsonPath("$.groups[2].revenue", is(2_100_000)))
        .andExpect(jsonPath("$.totalBookings", is(4)))
        .andExpect(jsonPath("$.totalRevenue", is(4_190_000)));

    // Month with zero completed bookings still returns all 3 groups with 0
    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.groups", hasSize(3)))
        .andExpect(jsonPath("$.totalBookings", is(0)))
        .andExpect(jsonPath("$.totalRevenue", is(0)));

    // Missing or invalid month -> 400
    mockMvc.perform(get("/api/reports/monthly")).andExpect(status().isBadRequest());
    for (String badMonth : List.of("", "2026-13", "2026-00", "2026-1", "2026/11", "abc")) {
      mockMvc.perform(get("/api/reports/monthly").param("month", badMonth))
          .andExpect(status().isBadRequest());
    }
  }
}
