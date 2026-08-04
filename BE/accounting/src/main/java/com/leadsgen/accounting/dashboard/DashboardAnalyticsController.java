package com.leadsgen.accounting.dashboard;

import com.leadsgen.accounting.dashboard.dto.DashboardAnalyticsResponse;
import com.leadsgen.accounting.dashboard.dto.DashboardFilterOptionsResponse;
import com.leadsgen.accounting.dashboard.dto.DashboardQueryRequest;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Số liệu tổng hợp cho trang Dashboard đối soát doanh thu (doc dashboard_analytics_mapping §3).
 * Read-only, gộp qua các lần import đã hoàn thành đối soát.
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardAnalyticsController {

  private final DashboardAnalyticsService analyticsService;

  /**
   * Toàn bộ số liệu dashboard trong 1 request. Bộ lọc gửi qua query param: {@code period}, {@code
   * from}, {@code to}, {@code sellerId}, {@code factoryPartner} (xem {@link
   * DashboardQueryRequest}).
   */
  @GetMapping("/analytics")
  public ApiResponse<DashboardAnalyticsResponse> analytics(@Valid DashboardQueryRequest query) {
    return ApiResponse.ok(analyticsService.analytics(query));
  }

  /** Giá trị đổ 2 dropdown lọc (seller / xưởng) theo đúng kỳ đang xem. */
  @GetMapping("/filter-options")
  public ApiResponse<DashboardFilterOptionsResponse> filterOptions(
      @Valid DashboardQueryRequest query) {
    return ApiResponse.ok(analyticsService.filterOptions(query));
  }
}
