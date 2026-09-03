package com.leadsgen.accounting.costreport.suppliercost.dto;

import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementBatch;
import java.time.Instant;
import java.util.UUID;

/**
 * 1 dòng trong tab "Lịch sử bổ sung" của đối soát giá vốn tự tính: file nào, lúc nào, thêm/đổi bao
 * nhiêu dòng, đã thu hồi chưa.
 *
 * @param canRevoke chỉ lần bổ sung MỚI NHẤT chưa thu hồi mới được thu hồi (LIFO) — thu hồi lần cũ
 *     trong khi lần mới còn hiệu lực sẽ ghi đè mất số của lần mới
 */
public record SupplierCostSupplementBatchResponse(
    UUID batchId,
    CostSupplementKind kind,
    String sourceFile,
    int rowsAdded,
    int rowsUpdated,
    Instant revokedAt,
    boolean canRevoke,
    Instant createdAt) {

  public static SupplierCostSupplementBatchResponse from(
      SupplierCostSupplementBatch b, boolean canRevoke) {
    return new SupplierCostSupplementBatchResponse(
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
