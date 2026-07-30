package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/**
 * Trang dữ liệu giá vốn đã lưu của 1 job (§1.16 list shape).
 *
 * @param totals hàng TỔNG của TOÀN BỘ dòng khớp bộ lọc (không phụ thuộc trang đang xem) — FE không
 *     tự cộng từ {@code items} nữa vì như vậy chỉ ra tổng của 1 trang
 */
public record CostRecordPageResponse(
    List<CostRecordResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    CostRecordTotals totals) {}
