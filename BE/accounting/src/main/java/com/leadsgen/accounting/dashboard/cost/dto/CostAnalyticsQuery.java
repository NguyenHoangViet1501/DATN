package com.leadsgen.accounting.dashboard.cost.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Bộ lọc dashboard giá vốn. Mọi field optional: không gửi gì = tháng hiện tại, tất cả xưởng, tất cả
 * seller. Luôn chỉ tính kỳ đối soát (giá vốn và doanh thu) ĐÃ HOÀN THÀNH.
 *
 * @param period "week" | "month" | "year" | "custom" (giống dashboard doanh thu)
 * @param workshop tag xưởng (đúng giá trị {@code options.workshops} trả về); rỗng = tất cả
 */
public record CostAnalyticsQuery(
    @Pattern(regexp = "(?i)week|month|year|custom", message = "period không hợp lệ") String period,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
    @Size(max = 64) String sellerId,
    @Size(max = 255) String workshop) {}
