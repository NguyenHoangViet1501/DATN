package com.leadsgen.accounting.reconciliation.history.dto;

import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import java.time.Instant;
import java.util.UUID;

/**
 * 1 đợt thay đổi của kỳ đối soát doanh thu.
 *
 * @param canRevoke chỉ đợt CHƯA thu hồi mới nhất của kỳ CHƯA hoàn thành mới được thu hồi
 */
public record RevenueHistoryBatchResponse(
    UUID batchId,
    RevenueHistoryKind kind,
    String sourceFile,
    int ordersChanged,
    int changesCount,
    int ordersMatchedAfter,
    int remakesAdded,
    String createdBy,
    Instant createdAt,
    Instant revokedAt,
    String revokedBy,
    boolean canRevoke) {}
