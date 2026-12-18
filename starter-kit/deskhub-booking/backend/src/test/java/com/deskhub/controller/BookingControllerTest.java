package com.deskhub.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.dto.ExtendBookingResponse;
import com.deskhub.exception.ApiException;
import com.deskhub.exception.GlobalExceptionHandler;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.service.BookingService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookingController.class)
@Import(GlobalExceptionHandler.class)
class BookingControllerTest {
  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private BookingService bookingService;

  @Test
  void getBookings_forwardsZoneTypeAndReturns200() throws Exception {
    Booking b = new Booking();
    b.setId(8L);
    b.setCustomerName("Bui Thanh Mai");
    b.setStatus(BookingStatus.ACTIVE);
    when(bookingService.listBookings("ACTIVE", "QUIET", "bui")).thenReturn(List.of(b));

    mockMvc.perform(get("/api/bookings")
            .param("status", "ACTIVE")
            .param("zoneType", "QUIET")
            .param("q", "bui"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[0].id").value(8));
  }

  @Test
  void getBookings_invalidZoneTypeReturns400() throws Exception {
    when(bookingService.listBookings(null, "INVALID", null))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter"));

    mockMvc.perform(get("/api/bookings").param("zoneType", "INVALID"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid zoneType filter"));
  }

  @Test
  void postCheckIn_returns200WithUpdatedBooking() throws Exception {
    Booking b = new Booking();
    b.setId(1L);
    b.setStatus(BookingStatus.ACTIVE);
    when(bookingService.checkInBooking(1L)).thenReturn(b);

    mockMvc.perform(post("/api/bookings/1/check-in"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.id").value(1))
        .andExpect(jsonPath("$.booking.status").value("ACTIVE"));
  }

  @Test
  void postExtend_returns200WithBookingFeeAndHistory() throws Exception {
    Booking b = new Booking();
    b.setId(10L);
    b.setEndDate(LocalDate.parse("2026-12-28"));
    b.setExtensionCount(1);
    b.setExtensionFee(710000);

    BookingExtension ext = new BookingExtension();
    ext.setId(1L);
    ext.setBookingId(10L);
    ext.setPreviousEndDate(LocalDate.parse("2026-12-20"));
    ext.setNewEndDate(LocalDate.parse("2026-12-28"));
    ext.setExtraDays(8);
    ext.setFee(710000);
    ext.setExtendedDate(LocalDate.parse("2026-12-15"));

    when(bookingService.extendBooking(eq(10L), any()))
        .thenReturn(new ExtendBookingResponse(b, 710000, List.of(ext)));

    mockMvc.perform(post("/api/bookings/10/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\": 8}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.id").value(10))
        .andExpect(jsonPath("$.fee").value(710000))
        .andExpect(jsonPath("$.history[0].extraDays").value(8));
  }

  @Test
  void getExtensions_returnsHistoryList() throws Exception {
    BookingExtension ext = new BookingExtension();
    ext.setId(1L);
    ext.setBookingId(10L);
    ext.setExtraDays(3);
    ext.setFee(300000);
    when(bookingService.getExtensionHistory(10L)).thenReturn(List.of(ext));

    mockMvc.perform(get("/api/bookings/10/extensions"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history[0].fee").value(300000));
  }

  @Test
  void postCheckout_returns200WithSettledBooking() throws Exception {
    Booking b = new Booking();
    b.setId(6L);
    b.setStatus(BookingStatus.COMPLETED);
    b.setOverstayFee(540000);
    b.setCardFee(200000);
    b.setRefundAmount(0);
    b.setExtraCharge(240000);
    b.setCheckoutDate(LocalDate.parse("2026-12-15"));
    when(bookingService.checkoutBooking(eq(6L), any())).thenReturn(b);

    mockMvc.perform(post("/api/bookings/6/checkout")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cardReturned\": false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status").value("COMPLETED"))
        .andExpect(jsonPath("$.booking.extraCharge").value(240000));
  }
}
