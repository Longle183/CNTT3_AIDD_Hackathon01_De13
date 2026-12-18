package com.deskhub.service;

import com.deskhub.dto.CheckoutBookingRequest;
import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.ExtendBookingRequest;
import com.deskhub.dto.ExtendBookingResponse;
import com.deskhub.dto.MonthlyReportResponse;
import com.deskhub.dto.ZoneTypeReportRow;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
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
  public static final int MIN_EXTRA_DAYS = 1;
  public static final int MAX_EXTRA_DAYS = 10;
  public static final int MAX_EXTENSIONS = 3;
  public static final int MAX_CUSTOMER_ACTIVE_DAYS = 20;
  public static final int FULL_RATE_EXTENSION_DAYS = 5;
  public static final int MAX_OVERSTAY_BILLABLE_DAYS = 3;
  public static final int LOST_CARD_FEE = 200_000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final BookingExtensionRepository bookingExtensionRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      BookingExtensionRepository bookingExtensionRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.bookingExtensionRepository = bookingExtensionRepository;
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

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream()
          .filter(b -> b.getZone() != null && b.getZone().getZoneType() == targetZoneType)
          .toList();
    }
    if (keyword != null) {
      String trimmed = keyword.trim();
      if (!trimmed.isEmpty()) {
        String normalized = trimmed.toLowerCase(Locale.ROOT);
        bookings = bookings.stream()
            .filter(b -> b.getCustomerName() != null
                && b.getCustomerName().toLowerCase(Locale.ROOT).contains(normalized))
            .toList();
      }
    }
    return bookings;
  }

  public Booking checkInBooking(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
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

  public static int calculateExtensionFee(int dailyRate, int extraDays) {
    int fullRateDays = Math.min(extraDays, FULL_RATE_EXTENSION_DAYS);
    int discountedDays = Math.max(0, extraDays - FULL_RATE_EXTENSION_DAYS);
    int discountedDailyRate = (int) Math.round(dailyRate * 0.7);
    return fullRateDays * dailyRate + discountedDays * discountedDailyRate;
  }

  private int parseExtraDays(ExtendBookingRequest request) {
    if (request == null || request.getExtraDays() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer from 1 to 10");
    }
    JsonNode node = request.getExtraDays();
    if (!node.isIntegralNumber() || !node.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer from 1 to 10");
    }
    int extraDays = node.intValue();
    if (extraDays < MIN_EXTRA_DAYS || extraDays > MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer from 1 to 10");
    }
    return extraDays;
  }

  @Transactional
  public ExtendBookingResponse extendBooking(Long id, ExtendBookingRequest request) {
    int extraDays = parseExtraDays(request);
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.RESERVED && booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }
    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Booking has already passed its endDate and cannot be extended");
    }
    if (booking.getExtensionCount() >= MAX_EXTENSIONS) {
      throw new ApiException(HttpStatus.CONFLICT, "A booking can be extended at most 3 times");
    }

    LocalDate newEndDate = oldEndDate.plusDays(extraDays);
    List<Booking> customerActiveBookings =
        bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES);
    int totalDays = lengthOf(booking.getStartDate(), newEndDate);
    for (Booking other : customerActiveBookings) {
      if (!booking.getId().equals(other.getId())) {
        totalDays += lengthOf(other.getStartDate(), other.getEndDate());
      }
    }
    if (totalDays > MAX_CUSTOMER_ACTIVE_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer total RESERVED/ACTIVE days cannot exceed 20 days");
    }

    if (isZoneFull(booking.getZone(), oldEndDate.plusDays(1), newEndDate, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of the extension period");
    }

    int fee = calculateExtensionFee(booking.getZone().getDailyRate(), extraDays);
    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking savedBooking = bookingRepository.save(booking);

    BookingExtension extension = new BookingExtension();
    extension.setBookingId(savedBooking.getId());
    extension.setPreviousEndDate(oldEndDate);
    extension.setNewEndDate(newEndDate);
    extension.setExtraDays(extraDays);
    extension.setFee(fee);
    extension.setExtendedDate(today);
    bookingExtensionRepository.save(extension);

    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(savedBooking.getId());
    return new ExtendBookingResponse(savedBooking, fee, history);
  }

  public List<BookingExtension> getExtensionHistory(Long id) {
    if (!bookingRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
    }
    return bookingExtensionRepository.findByBookingIdOrderByIdAsc(id);
  }

  private boolean parseCardReturned(CheckoutBookingRequest request) {
    if (request == null || request.getCardReturned() == null || !request.getCardReturned().isBoolean()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned must be a boolean (true or false)");
    }
    return request.getCardReturned().booleanValue();
  }

  @Transactional
  public Booking checkoutBooking(Long id, CheckoutBookingRequest request) {
    boolean cardReturned = parseCardReturned(request);
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can be checked out");
    }

    LocalDate today = getToday();
    long rawOverstayDays = ChronoUnit.DAYS.between(booking.getEndDate(), today);
    int overstayDays = (int) Math.max(0, rawOverstayDays);
    int billableOverstayDays = Math.min(overstayDays, MAX_OVERSTAY_BILLABLE_DAYS);

    int overstayFee = booking.getZone().getDailyRate() * billableOverstayDays;
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;
    int totalDeduction = overstayFee + cardFee;
    int deposit = booking.getDeposit();

    int refundAmount;
    int extraCharge;
    if (deposit >= totalDeduction) {
      refundAmount = deposit - totalDeduction;
      extraCharge = 0;
    } else {
      refundAmount = 0;
      extraCharge = totalDeduction - deposit;
    }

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
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM value");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(monthParam);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month");
    }

    LocalDate start = targetMonth.atDay(1);
    LocalDate end = targetMonth.atEndOfMonth();
    List<Booking> completed = bookingRepository.findByStatusAndCheckoutDateBetween(BookingStatus.COMPLETED, start, end);

    Map<ZoneType, Integer> counts = new EnumMap<>(ZoneType.class);
    Map<ZoneType, Long> revenues = new EnumMap<>(ZoneType.class);
    for (ZoneType type : ZoneType.values()) {
      counts.put(type, 0);
      revenues.put(type, 0L);
    }

    for (Booking booking : completed) {
      if (booking.getZone() == null || booking.getZone().getZoneType() == null) {
        continue;
      }
      ZoneType type = booking.getZone().getZoneType();
      long bookingRevenue = (long) booking.getBookingFee()
          + booking.getExtensionFee()
          + booking.getOverstayFee()
          + booking.getCardFee();
      counts.put(type, counts.get(type) + 1);
      revenues.put(type, revenues.get(type) + bookingRevenue);
    }

    List<ZoneTypeReportRow> groups = new ArrayList<>();
    int totalBookings = 0;
    long totalRevenue = 0L;
    for (ZoneType type : List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE)) {
      int count = counts.get(type);
      long rev = revenues.get(type);
      groups.add(new ZoneTypeReportRow(type, count, rev));
      totalBookings += count;
      totalRevenue += rev;
    }

    return new MonthlyReportResponse(monthParam, groups, totalBookings, totalRevenue);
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
}
