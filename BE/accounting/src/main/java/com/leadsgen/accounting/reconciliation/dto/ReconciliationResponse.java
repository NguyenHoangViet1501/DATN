package com.leadsgen.accounting.reconciliation.dto;

/** Kết quả 1 lần đối soát: doanh thu (toàn import) + đối soát order (phân trang). */
public record ReconciliationResponse(
    RevenueSummaryResponse revenue, OrderReconPageResponse orders) {}
