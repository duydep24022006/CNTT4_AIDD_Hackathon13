package com.deskhub.dto;

import com.deskhub.model.ZoneType;
import java.util.List;

public record MonthlyReportResponse(
    String month,
    List<ZoneGroupSummary> groups,
    int totalBookings,
    long totalRevenue) {

  public record ZoneGroupSummary(
      ZoneType zoneType,
      int bookingCount,
      long revenue) {}
}
