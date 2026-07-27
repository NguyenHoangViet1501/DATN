package com.leadsgen.accounting.dashboard.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Payload đầy đủ của trang Dashboard analytics — gộp trong 1 lần gọi để FE chỉ cần 1 request (doc
 * dashboard_analytics_mapping §3).
 *
 * <p>Dữ liệu chỉ lấy từ các lần import ĐÃ HOÀN THÀNH đối soát ({@code
 * sale_report_import_jobs.completed = true}) và mỗi order chỉ tính MỘT lần — bản của job hoàn thành
 * gần nhất — để re-import cùng kỳ không làm phồng doanh thu.
 *
 * @param period kỳ đã áp dụng ("week"/"month"/"year"/"custom")
 * @param startDate ngày bắt đầu thực tế đã lọc (inclusive)
 * @param endDate ngày kết thúc thực tế đã lọc (inclusive)
 */
public record DashboardAnalyticsResponse(
    String period,
    LocalDate startDate,
    LocalDate endDate,
    DashboardKpiResponse kpi,
    List<DashboardTimePointResponse> timeSeries,
    List<DashboardSellerResponse> topSellers,
    List<DashboardFactoryResponse> factories,
    DashboardStatusBreakdownResponse reconciliationStatus) {}
