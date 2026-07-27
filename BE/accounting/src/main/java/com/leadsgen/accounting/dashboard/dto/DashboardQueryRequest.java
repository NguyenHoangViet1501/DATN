package com.leadsgen.accounting.dashboard.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Bộ lọc của trang Dashboard (doc dashboard_analytics_mapping §2.6). Mọi field optional: không gửi
 * gì = xem tháng hiện tại, tất cả seller, tất cả xưởng.
 *
 * @param period "week" | "month" | "year" | "custom"; rỗng/không hợp lệ → "month"
 * @param from ngày bắt đầu (inclusive); có {@code from}/{@code to} thì kỳ tự chuyển sang "custom"
 * @param to ngày kết thúc (inclusive)
 * @param sellerId mã seller cần xem riêng; rỗng = tất cả
 * @param factoryPartner tên xưởng ĐÃ GỘP theo tag (đúng giá trị /filter-options trả về); rỗng = tất
 *     cả
 */
public record DashboardQueryRequest(
    @Pattern(regexp = "(?i)week|month|year|custom", message = "period không hợp lệ") String period,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
    @Size(max = 64) String sellerId,
    @Size(max = 255) String factoryPartner) {}
