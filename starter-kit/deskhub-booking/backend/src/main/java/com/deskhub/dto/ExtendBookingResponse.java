package com.deskhub.dto;

import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import java.util.List;

public class ExtendBookingResponse {
  private Booking booking;
  private int fee;
  private List<BookingExtension> history;

  public ExtendBookingResponse(Booking booking, int fee, List<BookingExtension> history) {
    this.booking = booking;
    this.fee = fee;
    this.history = history;
  }

  public Booking getBooking() {
    return booking;
  }

  public int getFee() {
    return fee;
  }

  public List<BookingExtension> getHistory() {
    return history;
  }
}
