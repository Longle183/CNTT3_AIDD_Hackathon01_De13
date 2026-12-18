package com.deskhub.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.dto.MonthlyReportResponse;
import com.deskhub.dto.ZoneTypeReportRow;
import com.deskhub.exception.ApiException;
import com.deskhub.exception.GlobalExceptionHandler;
import com.deskhub.model.ZoneType;
import com.deskhub.service.BookingService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
@Import(GlobalExceptionHandler.class)
class ReportControllerTest {
  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private BookingService bookingService;

  @Test
  void getMonthlyReport_returns200WithAllGroups() throws Exception {
    MonthlyReportResponse response = new MonthlyReportResponse(
        "2026-11",
        List.of(
            new ZoneTypeReportRow(ZoneType.OPEN, 2, 1340000L),
            new ZoneTypeReportRow(ZoneType.QUIET, 1, 750000L),
            new ZoneTypeReportRow(ZoneType.PRIVATE, 1, 2100000L)),
        4,
        4190000L);
    when(bookingService.getMonthlyReport("2026-11")).thenReturn(response);

    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-11"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.month").value("2026-11"))
        .andExpect(jsonPath("$.groups.length()").value(3))
        .andExpect(jsonPath("$.totalBookings").value(4))
        .andExpect(jsonPath("$.totalRevenue").value(4190000));
  }

  @Test
  void getMonthlyReport_invalidMonthReturns400() throws Exception {
    when(bookingService.getMonthlyReport("2026-13"))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "month is not a valid calendar month"));

    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-13"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("month is not a valid calendar month"));
  }
}
