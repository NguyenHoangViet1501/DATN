package com.leadsgen.accounting.dashboard;

import com.leadsgen.accounting.dashboard.dto.DashboardAnalyticsResponse;
import com.leadsgen.accounting.dashboard.dto.DashboardFilterOptionsResponse;
import com.leadsgen.accounting.dashboard.dto.DashboardQueryRequest;

/**
 * Số liệu tổng hợp cho trang Dashboard đối soát doanh thu (chỉ đọc, không đụng dữ liệu đối soát).
 */
public interface DashboardAnalyticsService {

  /**
   * Toàn bộ payload dashboard trong 1 lần gọi: KPI, xu hướng theo thời gian, top seller, thống kê
   * xưởng, phân bổ trạng thái đối soát.
   */
  DashboardAnalyticsResponse analytics(DashboardQueryRequest query);

  /** Giá trị đổ 2 dropdown lọc (seller / xưởng) theo đúng dữ liệu có thật trong kỳ đang xem. */
  DashboardFilterOptionsResponse filterOptions(DashboardQueryRequest query);
}
