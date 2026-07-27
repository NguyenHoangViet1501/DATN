package com.leadsgen.accounting.dashboard.dto;

/**
 * Phân bổ 4 trạng thái đối soát (doc §2.5): MATCHED (khớp), MISMATCH (lệch tiền), MISSING_PRICE
 * (thiếu bảng giá), NO_PAYMENT (chưa có thanh toán). Trạng thái không có đơn nào vẫn trả lát rỗng
 * (count = 0) để FE luôn vẽ đủ 4 phần chú giải.
 */
public record DashboardStatusBreakdownResponse(
    DashboardStatusSliceResponse matched,
    DashboardStatusSliceResponse mismatch,
    DashboardStatusSliceResponse missingPrice,
    DashboardStatusSliceResponse noPayment) {}
