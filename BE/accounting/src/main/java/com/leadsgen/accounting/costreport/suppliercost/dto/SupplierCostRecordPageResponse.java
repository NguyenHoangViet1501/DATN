package com.leadsgen.accounting.costreport.suppliercost.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Trang dòng đối soát của 1 lần chạy (§1.16 list shape) + hàng TỔNG tính trên toàn bộ dòng khớp bộ
 * lọc (không chỉ trang đang xem).
 *
 * @param allTotalDiffs các giá trị "Chênh lệch tổng" để dựng dropdown lọc của cột — tính trên TOÀN
 *     BỘ dòng khớp các bộ lọc khác, không chỉ trang đang xem
 * @param allNotes các giá trị "Ghi chú" để dựng dropdown lọc của cột (chuỗi rỗng = dòng chưa có ghi
 *     chú)
 */
public record SupplierCostRecordPageResponse(
    List<SupplierCostRecordResponse> items,
    SupplierCostTotals totals,
    int page,
    int size,
    long totalElements,
    int totalPages,
    List<BigDecimal> allTotalDiffs,
    List<String> allNotes,
    List<java.time.LocalDate> allPaymentDates,
    List<String> allPartners) {}
