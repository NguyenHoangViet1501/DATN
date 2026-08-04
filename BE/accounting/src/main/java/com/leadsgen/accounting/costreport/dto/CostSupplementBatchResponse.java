package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostSupplementBatch;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import java.time.Instant;
import java.util.UUID;

/**
 * 1 dòng trong tab "Lịch sử bổ sung": file nào, lúc nào, đổi bao nhiêu dòng, đã thu hồi chưa.
 *
 * @param canRevoke chỉ lần bổ sung MỚI NHẤT chưa thu hồi mới được thu hồi (LIFO) — thu hồi lần cũ
 *     trong khi lần mới còn hiệu lực sẽ ghi đè mất giá của lần mới
 */
public record CostSupplementBatchResponse(
    UUID batchId,
    CostSupplementKind kind,
    String sourceFile,
    int rowsAdded,
    int rowsUpdated,
    Instant revokedAt,
    boolean canRevoke,
    Instant createdAt) {

  public static CostSupplementBatchResponse from(CostSupplementBatch b, boolean canRevoke) {
    return new CostSupplementBatchResponse(
        b.getId(),
        b.getKind(),
        b.getSourceFile(),
        b.getRowsAdded(),
        b.getRowsUpdated(),
        b.getRevokedAt(),
        canRevoke,
        b.getCreatedAt());
  }
}
