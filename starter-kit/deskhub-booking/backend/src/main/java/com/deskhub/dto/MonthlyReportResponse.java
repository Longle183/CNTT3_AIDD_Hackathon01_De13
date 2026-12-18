package com.deskhub.dto;

import java.util.List;

public class MonthlyReportResponse {
  private String month;
  private List<ZoneTypeReportRow> groups;
  private int totalBookings;
  private long totalRevenue;

  public MonthlyReportResponse(String month, List<ZoneTypeReportRow> groups, int totalBookings, long totalRevenue) {
    this.month = month;
    this.groups = groups;
    this.totalBookings = totalBookings;
    this.totalRevenue = totalRevenue;
  }

  public String getMonth() {
    return month;
  }

  public List<ZoneTypeReportRow> getGroups() {
    return groups;
  }

  public int getTotalBookings() {
    return totalBookings;
  }

  public long getTotalRevenue() {
    return totalRevenue;
  }
}
