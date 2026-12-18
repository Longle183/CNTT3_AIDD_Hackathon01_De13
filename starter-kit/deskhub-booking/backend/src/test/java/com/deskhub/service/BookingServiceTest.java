package com.deskhub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock
  private BookingRepository bookingRepository;

  @Mock
  private ZoneRepository zoneRepository;

  private BookingService bookingService;

  private Zone openZone;
  private Zone quietZone;
  private Zone privateZone;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, zoneRepository, "2026-12-15");
    openZone = makeZone(1L, "Open Hall A", ZoneType.OPEN);
    quietZone = makeZone(3L, "Quiet Room 1", ZoneType.QUIET);
    privateZone = makeZone(5L, "Private Booth 1", ZoneType.PRIVATE);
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
}
