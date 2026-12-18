package com.deskhub.dto;

import com.deskhub.model.ZoneType;

public class ZoneTypeReportRow {
  private ZoneType zoneType;
  private int bookingCount;
  private long revenue;

  public ZoneTypeReportRow(ZoneType zoneType, int bookingCount, long revenue) {
    this.zoneType = zoneType;
    this.bookingCount = bookingCount;
    this.revenue = revenue;
  }

  public ZoneType getZoneType() {
    return zoneType;
  }

  public int getBookingCount() {
    return bookingCount;
  }

  public long getRevenue() {
    return revenue;
  }
}
