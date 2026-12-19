package com.leadsgen.accounting.dashboard.cost;

import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsQuery;
import com.leadsgen.accounting.dashboard.cost.dto.CostAnalyticsResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tab "Giá vốn" của trang Dashboard: thống kê đối soát giá vốn và lợi nhuận gộp. */
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class CostAnalyticsController {

  private final CostAnalyticsService analyticsService;

  /**
   * Toàn bộ số liệu trong 1 request. Lọc qua query param: {@code period}, {@code from}, {@code to},
   * {@code sellerId}, {@code workshop} (xem {@link CostAnalyticsQuery}).
   */
  @GetMapping("/cost-analytics")
  public ApiResponse<CostAnalyticsResponse> costAnalytics(@Valid CostAnalyticsQuery query) {
    return ApiResponse.ok(analyticsService.analytics(query));
  }
}
