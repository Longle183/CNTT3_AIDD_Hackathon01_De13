package com.deskhub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.deskhub.controller.BookingController;
import com.deskhub.controller.ReportController;
import com.deskhub.controller.ZoneController;
import com.deskhub.exception.GlobalExceptionHandler;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import com.deskhub.service.BookingService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Full end-to-end HTTP scenario test seeded with the exact sample dataset from init.sql
 * (TODAY = 2026-12-15), exercising real BookingController, ReportController, ZoneController,
 * BookingService, and GlobalExceptionHandler via Spring MockMvc.
 */
class EndToEndScenarioTest {
  private MockMvc mockMvc;
  private Map<Long, Zone> zones;
  private Map<Long, Booking> bookings;
  private List<BookingExtension> extensions;
  private AtomicLong extIdSeq;

  @BeforeEach
  void setUp() {
    zones = new LinkedHashMap<>();
    bookings = new LinkedHashMap<>();
    extensions = new ArrayList<>();
    extIdSeq = new AtomicLong(1);

    seedZones();
    seedBookings();

    ZoneRepository zoneRepo = mock(ZoneRepository.class);
    BookingRepository bookingRepo = mock(BookingRepository.class);
    BookingExtensionRepository extRepo = mock(BookingExtensionRepository.class);

    when(zoneRepo.findAllByOrderByIdAsc()).thenAnswer(inv -> zones.values().stream()
        .sorted(Comparator.comparing(Zone::getId)).toList());
    when(zoneRepo.findById(any())).thenAnswer(inv -> Optional.ofNullable(zones.get(inv.getArgument(0))));

    when(bookingRepo.findAllByOrderByIdAsc()).thenAnswer(inv -> bookings.values().stream()
        .sorted(Comparator.comparing(Booking::getId)).toList());
    when(bookingRepo.findById(any())).thenAnswer(inv -> Optional.ofNullable(bookings.get(inv.getArgument(0))));
    when(bookingRepo.existsById(any())).thenAnswer(inv -> bookings.containsKey(inv.getArgument(0)));
    when(bookingRepo.findByZoneIdAndStatusIn(any(), any())).thenAnswer(inv -> {
      Long zId = inv.getArgument(0);
      List<BookingStatus> st = inv.getArgument(1);
      return bookings.values().stream()
          .filter(b -> b.getZone().getId().equals(zId) && st.contains(b.getStatus()))
          .toList();
    });
    when(bookingRepo.findByCustomerNameAndStatusIn(any(), any())).thenAnswer(inv -> {
      String name = inv.getArgument(0);
      List<BookingStatus> st = inv.getArgument(1);
      return bookings.values().stream()
          .filter(b -> b.getCustomerName().equalsIgnoreCase(name) && st.contains(b.getStatus()))
          .toList();
    });
    when(bookingRepo.findByStatusAndCheckoutDateBetween(any(), any(), any())).thenAnswer(inv -> {
      BookingStatus st = inv.getArgument(0);
      LocalDate s = inv.getArgument(1);
      LocalDate e = inv.getArgument(2);
      return bookings.values().stream()
          .filter(b -> b.getStatus() == st && b.getCheckoutDate() != null
              && !b.getCheckoutDate().isBefore(s) && !b.getCheckoutDate().isAfter(e))
          .toList();
    });
    when(bookingRepo.save(any(Booking.class))).thenAnswer(inv -> {
      Booking b = inv.getArgument(0);
      bookings.put(b.getId(), b);
      return b;
    });

    when(extRepo.save(any(BookingExtension.class))).thenAnswer(inv -> {
      BookingExtension ex = inv.getArgument(0);
      if (ex.getId() == null) ex.setId(extIdSeq.getAndIncrement());
      extensions.add(ex);
      return ex;
    });
    when(extRepo.findByBookingIdOrderByIdAsc(any())).thenAnswer(inv -> {
      Long bId = inv.getArgument(0);
      return extensions.stream()
          .filter(e -> e.getBookingId().equals(bId))
          .sorted(Comparator.comparing(BookingExtension::getId))
          .toList();
    });

    BookingService service = new BookingService(bookingRepo, zoneRepo, extRepo, "2026-12-15");
    mockMvc = MockMvcBuilders.standaloneSetup(
            new BookingController(service),
            new ReportController(service),
            new ZoneController(service))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();
  }

  private void seedZones() {
    addZone(1L, "Open Hall A", ZoneType.OPEN, 4, 120000, 300000);
    addZone(2L, "Open Hall B", ZoneType.OPEN, 3, 100000, 200000);
    addZone(3L, "Quiet Room 1", ZoneType.QUIET, 2, 150000, 400000);
    addZone(4L, "Quiet Room 2", ZoneType.QUIET, 2, 180000, 500000);
    addZone(5L, "Private Booth 1", ZoneType.PRIVATE, 1, 300000, 800000);
    addZone(6L, "Private Booth 2", ZoneType.PRIVATE, 1, 250000, 600000);
  }

  private void addZone(Long id, String name, ZoneType type, int seats, int rate, int deposit) {
    Zone z = new Zone();
    z.setId(id);
    z.setName(name);
    z.setZoneType(type);
    z.setSeatCount(seats);
    z.setDailyRate(rate);
    z.setDeposit(deposit);
    zones.put(id, z);
  }

  private void seedBookings() {
    addBooking(1L, 1L, "Nguyen Minh Anh", "2026-12-15", "2026-12-19", 600000, 300000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(2L, 3L, "Tran Quoc Bao", "2026-12-17", "2026-12-20", 600000, 400000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(3L, 5L, "Pham Gia Huy", "2026-12-10", "2026-12-16", 2100000, 800000, BookingStatus.ACTIVE, 0, 0, 0, 0, 0, 0, null);
    addBooking(4L, 5L, "Le Thu Ha", "2026-12-18", "2026-12-22", 1500000, 800000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(5L, 2L, "Vo Lan Chi", "2026-12-08", "2026-12-14", 700000, 200000, BookingStatus.ACTIVE, 0, 0, 0, 0, 0, 0, null);
    addBooking(6L, 4L, "Hoang Duc Anh", "2026-12-01", "2026-12-10", 1800000, 500000, BookingStatus.ACTIVE, 0, 0, 0, 0, 0, 0, null);
    addBooking(7L, 1L, "Nguyen Minh Anh", "2026-12-22", "2026-12-31", 1200000, 300000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(8L, 3L, "Bui Thanh Mai", "2026-12-12", "2026-12-15", 600000, 400000, BookingStatus.ACTIVE, 0, 0, 0, 0, 0, 0, null);
    addBooking(9L, 6L, "Dang Quang Vinh", "2026-12-11", "2026-12-18", 750000, 600000, BookingStatus.ACTIVE, 3, 1250000, 0, 0, 0, 0, null);
    addBooking(10L, 2L, "Ngo Bao Chau", "2026-12-14", "2026-12-20", 700000, 200000, BookingStatus.ACTIVE, 0, 0, 0, 0, 0, 0, null);
    addBooking(11L, 4L, "Ly Hoang Yen", "2026-12-16", "2026-12-19", 720000, 500000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(12L, 4L, "Ly Hoang Yen", "2026-12-20", "2026-12-31", 2160000, 500000, BookingStatus.CANCELLED, 0, 0, 0, 0, 0, 0, null);
    addBooking(13L, 3L, "Mai Phuong Thao", "2026-11-02", "2026-11-06", 750000, 400000, BookingStatus.COMPLETED, 0, 0, 0, 0, 400000, 0, "2026-11-06");
    addBooking(14L, 5L, "Cao Minh Tri", "2026-11-10", "2026-11-14", 1500000, 800000, BookingStatus.COMPLETED, 0, 0, 600000, 0, 200000, 0, "2026-11-16");
    addBooking(15L, 1L, "Phan Ngoc Han", "2026-11-20", "2026-11-26", 480000, 300000, BookingStatus.COMPLETED, 1, 360000, 0, 200000, 100000, 0, "2026-11-26");
    addBooking(16L, 2L, "Duong Thu Trang", "2026-12-01", "2026-12-05", 500000, 200000, BookingStatus.COMPLETED, 0, 0, 0, 0, 200000, 0, "2026-12-05");
    addBooking(17L, 6L, "Kieu Anh Tuan", "2026-12-02", "2026-12-06", 1250000, 600000, BookingStatus.COMPLETED, 0, 0, 750000, 0, 0, 150000, "2026-12-10");
    addBooking(18L, 4L, "Ha Thi Lan", "2026-11-25", "2026-11-28", 720000, 500000, BookingStatus.CANCELLED, 0, 0, 0, 0, 0, 0, null);
    addBooking(19L, 3L, "Lam Quoc Viet", "2026-12-03", "2026-12-09", 600000, 400000, BookingStatus.COMPLETED, 1, 450000, 0, 0, 400000, 0, "2026-12-09");
    addBooking(20L, 2L, "To Gia Bao", "2026-12-20", "2026-12-24", 500000, 200000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(21L, 1L, "Tran Quoc Bao", "2026-12-09", "2026-12-13", 600000, 300000, BookingStatus.RESERVED, 0, 0, 0, 0, 0, 0, null);
    addBooking(22L, 2L, "Bui Thanh Mai", "2026-11-16", "2026-11-18", 300000, 200000, BookingStatus.COMPLETED, 0, 0, 0, 0, 200000, 0, "2026-11-18");
  }

  private void addBooking(Long id, Long zoneId, String customer, String start, String end,
      int fee, int deposit, BookingStatus status, int extCount, int extFee,
      int overstayFee, int cardFee, int refund, int extra, String checkout) {
    Booking b = new Booking();
    b.setId(id);
    b.setZone(zones.get(zoneId));
    b.setCustomerName(customer);
    b.setStartDate(LocalDate.parse(start));
    b.setEndDate(LocalDate.parse(end));
    b.setBookingFee(fee);
    b.setDeposit(deposit);
    b.setStatus(status);
    b.setExtensionCount(extCount);
    b.setExtensionFee(extFee);
    b.setOverstayFee(overstayFee);
    b.setCardFee(cardFee);
    b.setRefundAmount(refund);
    b.setExtraCharge(extra);
    b.setCheckoutDate(checkout == null ? null : LocalDate.parse(checkout));
    bookings.put(id, b);
  }

  private void callAndLog(String tag, String method, String uri, String body, int expectedStatus) throws Exception {
    MvcResult res;
    if ("GET".equals(method)) {
      res = mockMvc.perform(get(uri)).andReturn();
    } else {
      var req = post(uri);
      if (body != null) {
        req = req.contentType(MediaType.APPLICATION_JSON).content(body);
      }
      res = mockMvc.perform(req).andReturn();
    }
    int status = res.getResponse().getStatus();
    String respBody = res.getResponse().getContentAsString();
    System.out.println("=== " + tag + " | " + method + " " + uri + (body != null ? " " + body : "") + " ===");
    System.out.println("HTTP " + status + " -> " + respBody);
    assertEquals(expectedStatus, status, "Unexpected status for " + tag);
  }

  @Test
  void runFullHackathonScenarios() throws Exception {
    // 4.1
    callAndLog("4.1-search-bui", "GET", "/api/bookings?q=bui", null, 200);
    callAndLog("4.1-search-leading-space-Ly", "GET", "/api/bookings?q= Ly", null, 200);
    callAndLog("4.1-filter-quiet-active", "GET", "/api/bookings?zoneType=QUIET&status=ACTIVE", null, 200);
    callAndLog("4.1-invalid-zoneType", "GET", "/api/bookings?zoneType=VIP", null, 400);
    callAndLog("4.1-checkin-1-ok", "POST", "/api/bookings/1/check-in", null, 200);
    callAndLog("4.1-checkin-4-future", "POST", "/api/bookings/4/check-in", null, 409);
    callAndLog("4.1-checkin-21-expired", "POST", "/api/bookings/21/check-in", null, 409);
    callAndLog("4.1-checkin-999-not-found", "POST", "/api/bookings/999/check-in", null, 404);

    // 4.2
    callAndLog("4.2-extend-1-over-20-days", "POST", "/api/bookings/1/extend", "{\"extraDays\": 6}", 409);
    callAndLog("4.2-extend-1-plus-5-days", "POST", "/api/bookings/1/extend", "{\"extraDays\": 5}", 200);
    callAndLog("4.2-extend-10-plus-8-days", "POST", "/api/bookings/10/extend", "{\"extraDays\": 8}", 200);
    callAndLog("4.2-verify-zones-rate", "GET", "/api/zones", null, 200);
    callAndLog("4.2-extend-11-cancelled-ignored", "POST", "/api/bookings/11/extend", "{\"extraDays\": 8}", 200);
    callAndLog("4.2-extend-9-4th-time", "POST", "/api/bookings/9/extend", "{\"extraDays\": 1}", 409);
    callAndLog("4.2-extend-5-overdue", "POST", "/api/bookings/5/extend", "{\"extraDays\": 2}", 409);
    callAndLog("4.2-extend-invalid-decimal", "POST", "/api/bookings/1/extend", "{\"extraDays\": 2.5}", 400);
    callAndLog("4.2-extend-invalid-string", "POST", "/api/bookings/1/extend", "{\"extraDays\": \"abc\"}", 400);
    callAndLog("4.2-get-10-history", "GET", "/api/bookings/10/extensions", null, 200);

    // 4.3
    callAndLog("4.3-extend-3-zone-full", "POST", "/api/bookings/3/extend", "{\"extraDays\": 2}", 409);
    callAndLog("4.3-checkout-5-overstay-1-card-ok", "POST", "/api/bookings/5/checkout", "{\"cardReturned\": true}", 200);
    callAndLog("4.3-checkout-6-overstay-5-cap-3-card-lost", "POST", "/api/bookings/6/checkout", "{\"cardReturned\": false}", 200);
    callAndLog("4.3-checkout-8-missing-cardReturned", "POST", "/api/bookings/8/checkout", "{}", 400);
    callAndLog("4.3-checkout-2-not-checked-in", "POST", "/api/bookings/2/checkout", "{\"cardReturned\": true}", 409);
    callAndLog("4.3-report-2026-11", "GET", "/api/reports/monthly?month=2026-11", null, 200);
    callAndLog("4.3-report-invalid-2026-13", "GET", "/api/reports/monthly?month=2026-13", null, 400);
  }
}
