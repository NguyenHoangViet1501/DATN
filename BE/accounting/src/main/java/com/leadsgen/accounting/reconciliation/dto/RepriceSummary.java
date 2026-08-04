package com.leadsgen.accounting.reconciliation.dto;

/**
 * Kết quả "đối soát lại theo bảng giá hiện tại" của 1 job. Chỉ đơn CHƯA khớp và CHƯA sửa tay được
 * tính lại, nên {@code ordersMatched} = số đơn VỪA chuyển sang khớp nhờ bảng giá mới. JSON key →
 * snake_case.
 */
public record RepriceSummary(
    int ordersScanned,
    int ordersPricedNow,
    int ordersStillMissingPrice,
    int ordersChanged,
    int ordersMatched,
    int ordersSkippedManual) {}
