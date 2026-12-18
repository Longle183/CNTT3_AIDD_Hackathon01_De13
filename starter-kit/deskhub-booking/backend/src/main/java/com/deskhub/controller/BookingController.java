package com.deskhub.controller;

import com.deskhub.dto.CheckoutBookingRequest;
import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.ExtendBookingRequest;
import com.deskhub.dto.ExtendBookingResponse;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.service.BookingService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
  private final BookingService bookingService;

  public BookingController(BookingService bookingService) {
    this.bookingService = bookingService;
  }

  @GetMapping
  public Map<String, List<Booking>> listBookings(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String zoneType,
      @RequestParam(required = false) String q) {
    return Map.of("bookings", bookingService.listBookings(status, zoneType, q));
  }

  @PostMapping
  public ResponseEntity<Map<String, Booking>> createBooking(@RequestBody CreateBookingRequest request) {
    Booking created = bookingService.createBooking(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("booking", created));
  }

  @PostMapping("/{id}/check-in")
  public ResponseEntity<Map<String, Booking>> checkInBooking(@PathVariable Long id) {
    Booking updated = bookingService.checkInBooking(id);
    return ResponseEntity.ok(Map.of("booking", updated));
  }

  @PostMapping("/{id}/extend")
  public ResponseEntity<ExtendBookingResponse> extendBooking(
      @PathVariable Long id,
      @RequestBody(required = false) ExtendBookingRequest request) {
    return ResponseEntity.ok(bookingService.extendBooking(id, request));
  }

  @GetMapping("/{id}/extensions")
  public Map<String, List<BookingExtension>> getExtensionHistory(@PathVariable Long id) {
    return Map.of("history", bookingService.getExtensionHistory(id));
  }

  @PostMapping("/{id}/checkout")
  public ResponseEntity<Map<String, Booking>> checkoutBooking(
      @PathVariable Long id,
      @RequestBody(required = false) CheckoutBookingRequest request) {
    Booking updated = bookingService.checkoutBooking(id, request);
    return ResponseEntity.ok(Map.of("booking", updated));
  }
}
