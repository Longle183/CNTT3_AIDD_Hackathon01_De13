package com.deskhub.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.exception.ApiException;
import com.deskhub.exception.GlobalExceptionHandler;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.service.BookingService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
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
}
