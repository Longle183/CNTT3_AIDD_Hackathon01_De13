package com.deskhub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.deskhub.dto.CheckoutBookingRequest;
import com.deskhub.dto.ExtendBookingRequest;
import com.deskhub.dto.ExtendBookingResponse;
import com.deskhub.dto.MonthlyReportResponse;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock
  private BookingRepository bookingRepository;

  @Mock
  private ZoneRepository zoneRepository;

  @Mock
  private BookingExtensionRepository bookingExtensionRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();
  private BookingService bookingService;

  private Zone openZone;
  private Zone quietZone;
  private Zone privateZone;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, zoneRepository, bookingExtensionRepository, "2026-12-15");
    openZone = makeZone(1L, "Open Hall A", ZoneType.OPEN);
    quietZone = makeZone(3L, "Quiet Room 1", ZoneType.QUIET);
    privateZone = makeZone(5L, "Private Booth 1", ZoneType.PRIVATE);
  }

  private ExtendBookingRequest makeExtendRequest(String rawJson) throws Exception {
    return objectMapper.readValue(rawJson, ExtendBookingRequest.class);
  }

  private CheckoutBookingRequest makeCheckoutRequest(String rawJson) throws Exception {
    return objectMapper.readValue(rawJson, CheckoutBookingRequest.class);
  }

  private Zone makeZone(Long id, String name, ZoneType type) {
    Zone z = new Zone();
    z.setId(id);
    z.setName(name);
    z.setZoneType(type);
    z.setSeatCount(2);
    z.setDailyRate(150000);
    z.setDeposit(300000);
    return z;
  }

  private Booking makeBooking(Long id, Zone zone, String customerName, BookingStatus status, String start, String end) {
    Booking b = new Booking();
    b.setId(id);
    b.setZone(zone);
    b.setCustomerName(customerName);
    b.setStatus(status);
    b.setStartDate(LocalDate.parse(start));
    b.setEndDate(LocalDate.parse(end));
    return b;
  }

  @Test
  void listBookings_trimsAndMatchesCustomerNameCaseInsensitively() {
    Booking b1 = makeBooking(8L, quietZone, "Bui Thanh Mai", BookingStatus.ACTIVE, "2026-12-12", "2026-12-15");
    Booking b2 = makeBooking(22L, openZone, "Bui Thanh Mai", BookingStatus.COMPLETED, "2026-11-16", "2026-11-18");
    Booking b3 = makeBooking(11L, quietZone, "Ly Hoang Yen", BookingStatus.RESERVED, "2026-12-16", "2026-12-19");
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2, b3));

    List<Booking> buiResults = bookingService.listBookings(null, null, "bui");
    assertEquals(List.of(8L, 22L), buiResults.stream().map(Booking::getId).toList());

    List<Booking> lyResults = bookingService.listBookings(null, null, "  Ly  ");
    assertEquals(List.of(11L), lyResults.stream().map(Booking::getId).toList());

    List<Booking> blankResults = bookingService.listBookings(null, null, "   ");
    assertEquals(3, blankResults.size());
  }

  @Test
  void listBookings_filtersByZoneTypeStatusAndKeywordCombined() {
    Booking b6 = makeBooking(6L, quietZone, "Hoang Duc Anh", BookingStatus.ACTIVE, "2026-12-01", "2026-12-10");
    Booking b8 = makeBooking(8L, quietZone, "Bui Thanh Mai", BookingStatus.ACTIVE, "2026-12-12", "2026-12-15");
    Booking b1 = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED, "2026-12-15", "2026-12-19");
    Booking b3 = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE, "2026-12-10", "2026-12-16");
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b3, b6, b8));

    List<Booking> quietActive = bookingService.listBookings("ACTIVE", "QUIET", null);
    assertEquals(List.of(6L, 8L), quietActive.stream().map(Booking::getId).toList());

    List<Booking> combined = bookingService.listBookings("ACTIVE", "QUIET", "  mai ");
    assertEquals(List.of(8L), combined.stream().map(Booking::getId).toList());
  }

  @Test
  void listBookings_invalidZoneTypeThrows400() {
    ApiException ex = assertThrows(ApiException.class,
        () -> bookingService.listBookings(null, "VIP", null));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void checkInBooking_notFoundThrows404() {
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void checkInBooking_nonReservedThrows409() {
    Booking active = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE, "2026-12-10", "2026-12-16");
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(active));
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(3L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void checkInBooking_beforeStartDateOrAfterEndDateThrows409() {
    Booking future = makeBooking(4L, privateZone, "Le Thu Ha", BookingStatus.RESERVED, "2026-12-18", "2026-12-22");
    when(bookingRepository.findById(4L)).thenReturn(Optional.of(future));
    ApiException futureEx = assertThrows(ApiException.class, () -> bookingService.checkInBooking(4L));
    assertEquals(HttpStatus.CONFLICT, futureEx.getStatus());

    Booking expired = makeBooking(21L, openZone, "Tran Quoc Bao", BookingStatus.RESERVED, "2026-12-09", "2026-12-13");
    when(bookingRepository.findById(21L)).thenReturn(Optional.of(expired));
    ApiException expiredEx = assertThrows(ApiException.class, () -> bookingService.checkInBooking(21L));
    assertEquals(HttpStatus.CONFLICT, expiredEx.getStatus());
  }

  @Test
  void checkInBooking_withinPeriodInclusiveSucceeds() {
    Booking onStart = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED, "2026-12-15", "2026-12-19");
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(onStart));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking resultStart = bookingService.checkInBooking(1L);
    assertEquals(BookingStatus.ACTIVE, resultStart.getStatus());

    Booking onEnd = makeBooking(2L, openZone, "Test End", BookingStatus.RESERVED, "2026-12-10", "2026-12-15");
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(onEnd));

    Booking resultEnd = bookingService.checkInBooking(2L);
    assertEquals(BookingStatus.ACTIVE, resultEnd.getStatus());
  }

  @Test
  void extendBooking_invalidExtraDaysThrows400() throws Exception {
    String[] invalidPayloads = {
      "{}",
      "{\"extraDays\": null}",
      "{\"extraDays\": \"5\"}",
      "{\"extraDays\": \"abc\"}",
      "{\"extraDays\": 2.5}",
      "{\"extraDays\": 2.0}",
      "{\"extraDays\": 0}",
      "{\"extraDays\": -1}",
      "{\"extraDays\": 11}"
    };
    for (String payload : invalidPayloads) {
      ExtendBookingRequest req = makeExtendRequest(payload);
      ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, req),
          "Expected 400 for payload: " + payload);
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus(), "Payload: " + payload);
    }
  }

  @Test
  void extendBooking_notFoundOrInvalidStatusOrExpiredOrMaxExtensions() throws Exception {
    ExtendBookingRequest req = makeExtendRequest("{\"extraDays\": 2}");

    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    assertEquals(HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(999L, req)).getStatus());

    Booking completed = makeBooking(13L, quietZone, "Mai Phuong Thao", BookingStatus.COMPLETED, "2026-11-02", "2026-11-06");
    when(bookingRepository.findById(13L)).thenReturn(Optional.of(completed));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(13L, req)).getStatus());

    Booking expired = makeBooking(5L, openZone, "Vo Lan Chi", BookingStatus.ACTIVE, "2026-12-08", "2026-12-14");
    when(bookingRepository.findById(5L)).thenReturn(Optional.of(expired));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(5L, req)).getStatus());

    Booking maxExt = makeBooking(9L, privateZone, "Dang Quang Vinh", BookingStatus.ACTIVE, "2026-12-11", "2026-12-18");
    maxExt.setExtensionCount(3);
    when(bookingRepository.findById(9L)).thenReturn(Optional.of(maxExt));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(9L, req)).getStatus());
  }

  @Test
  void extendBooking_enforces20DayCustomerQuota() throws Exception {
    Booking b1 = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED, "2026-12-15", "2026-12-19");
    Booking b7 = makeBooking(7L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED, "2026-12-22", "2026-12-31");
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(bookingRepository.findByCustomerNameAndStatusIn("Nguyen Minh Anh", List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b1, b7));

    // 5 + 6 + 10 = 21 > 20 -> 409
    ExtendBookingRequest overQuota = makeExtendRequest("{\"extraDays\": 6}");
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, overQuota)).getStatus());

    // 5 + 5 + 10 = 20 -> OK
    when(bookingRepository.findByZoneIdAndStatusIn(eq(1L), any())).thenReturn(List.of(b1, b7));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(bookingExtensionRepository.save(any(BookingExtension.class))).thenAnswer(inv -> inv.getArgument(0));
    when(bookingExtensionRepository.findByBookingIdOrderByIdAsc(1L)).thenReturn(List.of());

    ExtendBookingResponse ok = bookingService.extendBooking(1L, makeExtendRequest("{\"extraDays\": 5}"));
    assertEquals(LocalDate.parse("2026-12-24"), ok.getBooking().getEndDate());
  }

  @Test
  void extendBooking_calculatesDiscountedFeeAndPersistsHistory() throws Exception {
    Zone openHallB = makeZone(2L, "Open Hall B", ZoneType.OPEN);
    openHallB.setDailyRate(100000);
    openHallB.setSeatCount(3);
    Booking b10 = makeBooking(10L, openHallB, "Ngo Bao Chau", BookingStatus.ACTIVE, "2026-12-14", "2026-12-20");

    when(bookingRepository.findById(10L)).thenReturn(Optional.of(b10));
    when(bookingRepository.findByCustomerNameAndStatusIn("Ngo Bao Chau", List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b10));
    when(bookingRepository.findByZoneIdAndStatusIn(eq(2L), any())).thenReturn(List.of(b10));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    ArgumentCaptor<BookingExtension> extCaptor = ArgumentCaptor.forClass(BookingExtension.class);
    when(bookingExtensionRepository.save(extCaptor.capture())).thenAnswer(inv -> inv.getArgument(0));
    when(bookingExtensionRepository.findByBookingIdOrderByIdAsc(10L)).thenAnswer(inv -> List.of(extCaptor.getValue()));

    ExtendBookingResponse response = bookingService.extendBooking(10L, makeExtendRequest("{\"extraDays\": 8}"));

    assertEquals(710000, response.getFee());
    assertEquals(LocalDate.parse("2026-12-28"), response.getBooking().getEndDate());
    assertEquals(1, response.getBooking().getExtensionCount());
    assertEquals(710000, response.getBooking().getExtensionFee());
    assertEquals(100000, openHallB.getDailyRate());
    assertEquals(1, response.getHistory().size());

    BookingExtension savedExt = extCaptor.getValue();
    assertEquals(LocalDate.parse("2026-12-20"), savedExt.getPreviousEndDate());
    assertEquals(LocalDate.parse("2026-12-28"), savedExt.getNewEndDate());
    assertEquals(8, savedExt.getExtraDays());
    assertEquals(710000, savedExt.getFee());
    assertEquals(LocalDate.parse("2026-12-15"), savedExt.getExtendedDate());
  }

  @Test
  void extendBooking_zoneFullOnAddedDaysThrows409() throws Exception {
    Zone privateBooth = makeZone(5L, "Private Booth 1", ZoneType.PRIVATE);
    privateBooth.setSeatCount(1);
    Booking b3 = makeBooking(3L, privateBooth, "Pham Gia Huy", BookingStatus.ACTIVE, "2026-12-10", "2026-12-16");
    Booking b4 = makeBooking(4L, privateBooth, "Le Thu Ha", BookingStatus.RESERVED, "2026-12-18", "2026-12-22");

    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findByCustomerNameAndStatusIn("Pham Gia Huy", List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b3));
    when(bookingRepository.findByZoneIdAndStatusIn(eq(5L), any())).thenReturn(List.of(b3, b4));

    // Extending b3 by 2 days -> 2026-12-17..2026-12-18 overlaps with b4 on 2026-12-18 (seatCount=1) -> 409
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(3L, makeExtendRequest("{\"extraDays\": 2}"))).getStatus());
  }

  @Test
  void checkoutBooking_invalidCardReturnedThrows400() throws Exception {
    String[] invalidPayloads = {
      "{}",
      "{\"cardReturned\": null}",
      "{\"cardReturned\": \"true\"}",
      "{\"cardReturned\": \"abc\"}",
      "{\"cardReturned\": 1}"
    };
    for (String payload : invalidPayloads) {
      CheckoutBookingRequest req = makeCheckoutRequest(payload);
      ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkoutBooking(5L, req),
          "Expected 400 for payload: " + payload);
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void checkoutBooking_notFoundOrNonActiveThrows404Or409() throws Exception {
    CheckoutBookingRequest req = makeCheckoutRequest("{\"cardReturned\": true}");

    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    assertEquals(HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> bookingService.checkoutBooking(999L, req)).getStatus());

    Booking reserved = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED, "2026-12-15", "2026-12-19");
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(reserved));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> bookingService.checkoutBooking(1L, req)).getStatus());
  }

  @Test
  void checkoutBooking_calculatesOverstayCapCardFeeAndDepositSettlement() throws Exception {
    Zone openHallB = makeZone(2L, "Open Hall B", ZoneType.OPEN);
    openHallB.setDailyRate(100000);
    Booking b5 = makeBooking(5L, openHallB, "Vo Lan Chi", BookingStatus.ACTIVE, "2026-12-08", "2026-12-14");
    b5.setDeposit(200000);
    when(bookingRepository.findById(5L)).thenReturn(Optional.of(b5));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking checkedOut5 = bookingService.checkoutBooking(5L, makeCheckoutRequest("{\"cardReturned\": true}"));
    assertEquals(100000, checkedOut5.getOverstayFee());
    assertEquals(0, checkedOut5.getCardFee());
    assertEquals(100000, checkedOut5.getRefundAmount());
    assertEquals(0, checkedOut5.getExtraCharge());
    assertEquals(BookingStatus.COMPLETED, checkedOut5.getStatus());
    assertEquals(LocalDate.parse("2026-12-15"), checkedOut5.getCheckoutDate());

    Zone quietRoom2 = makeZone(4L, "Quiet Room 2", ZoneType.QUIET);
    quietRoom2.setDailyRate(180000);
    Booking b6 = makeBooking(6L, quietRoom2, "Hoang Duc Anh", BookingStatus.ACTIVE, "2026-12-01", "2026-12-10");
    b6.setDeposit(500000);
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(b6));

    Booking checkedOut6 = bookingService.checkoutBooking(6L, makeCheckoutRequest("{\"cardReturned\": false}"));
    assertEquals(540000, checkedOut6.getOverstayFee());
    assertEquals(200000, checkedOut6.getCardFee());
    assertEquals(0, checkedOut6.getRefundAmount());
    assertEquals(240000, checkedOut6.getExtraCharge());
    assertEquals(BookingStatus.COMPLETED, checkedOut6.getStatus());
    assertEquals(LocalDate.parse("2026-12-15"), checkedOut6.getCheckoutDate());

    Booking early = makeBooking(10L, openHallB, "Ngo Bao Chau", BookingStatus.ACTIVE, "2026-12-14", "2026-12-20");
    early.setDeposit(200000);
    when(bookingRepository.findById(10L)).thenReturn(Optional.of(early));

    Booking checkedOutEarly = bookingService.checkoutBooking(10L, makeCheckoutRequest("{\"cardReturned\": true}"));
    assertEquals(0, checkedOutEarly.getOverstayFee());
    assertEquals(0, checkedOutEarly.getCardFee());
    assertEquals(200000, checkedOutEarly.getRefundAmount());
    assertEquals(0, checkedOutEarly.getExtraCharge());
  }

  @Test
  void getMonthlyReport_invalidMonthThrows400() {
    String[] invalidMonths = { null, "", "2026-13", "2026-00", "2026-1", "2026/11", "abc" };
    for (String m : invalidMonths) {
      ApiException ex = assertThrows(ApiException.class, () -> bookingService.getMonthlyReport(m),
          "Expected 400 for month: " + m);
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void getMonthlyReport_aggregatesByZoneTypeAndReturnsAllThreeGroups() {
    Booking b13 = makeBooking(13L, quietZone, "Mai Phuong Thao", BookingStatus.COMPLETED, "2026-11-02", "2026-11-06");
    b13.setBookingFee(750000);
    b13.setCheckoutDate(LocalDate.parse("2026-11-06"));

    Booking b14 = makeBooking(14L, privateZone, "Cao Minh Tri", BookingStatus.COMPLETED, "2026-11-10", "2026-11-14");
    b14.setBookingFee(1500000);
    b14.setOverstayFee(600000);
    b14.setCheckoutDate(LocalDate.parse("2026-11-16"));

    Booking b15 = makeBooking(15L, openZone, "Phan Ngoc Han", BookingStatus.COMPLETED, "2026-11-20", "2026-11-26");
    b15.setBookingFee(480000);
    b15.setExtensionFee(360000);
    b15.setCardFee(200000);
    b15.setCheckoutDate(LocalDate.parse("2026-11-26"));

    Booking b22 = makeBooking(22L, openZone, "Bui Thanh Mai", BookingStatus.COMPLETED, "2026-11-16", "2026-11-18");
    b22.setBookingFee(300000);
    b22.setCheckoutDate(LocalDate.parse("2026-11-18"));

    when(bookingRepository.findByStatusAndCheckoutDateBetween(
        BookingStatus.COMPLETED, LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30")))
        .thenReturn(List.of(b13, b14, b15, b22));

    MonthlyReportResponse report = bookingService.getMonthlyReport("2026-11");
    assertEquals("2026-11", report.getMonth());
    assertEquals(3, report.getGroups().size());
    assertEquals(ZoneType.OPEN, report.getGroups().get(0).getZoneType());
    assertEquals(2, report.getGroups().get(0).getBookingCount());
    assertEquals(1340000L, report.getGroups().get(0).getRevenue());

    assertEquals(ZoneType.QUIET, report.getGroups().get(1).getZoneType());
    assertEquals(1, report.getGroups().get(1).getBookingCount());
    assertEquals(750000L, report.getGroups().get(1).getRevenue());

    assertEquals(ZoneType.PRIVATE, report.getGroups().get(2).getZoneType());
    assertEquals(1, report.getGroups().get(2).getBookingCount());
    assertEquals(2100000L, report.getGroups().get(2).getRevenue());

    assertEquals(4, report.getTotalBookings());
    assertEquals(4190000L, report.getTotalRevenue());
  }
}
