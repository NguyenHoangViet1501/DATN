package com.leadsgen.accounting.costreport.suppliercost.dto;

import java.util.List;

/**
 * Trang dòng đối soát của 1 lần chạy (§1.16 list shape) + hàng TỔNG tính trên toàn bộ dòng khớp bộ
 * lọc (không chỉ trang đang xem).
 */
public record SupplierCostRecordPageResponse(
    List<SupplierCostRecordResponse> items,
    SupplierCostTotals totals,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
