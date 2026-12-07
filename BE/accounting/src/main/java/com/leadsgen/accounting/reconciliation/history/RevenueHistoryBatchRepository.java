package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryBatch;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RevenueHistoryBatchRepository extends JpaRepository<RevenueHistoryBatch, UUID> {

  /**
   * Danh sách đợt của 1 kỳ, mới nhất trước — KHÔNG kéo 2 cột LONGBLOB (projection), vì danh sách chỉ
   * cần số đếm.
   */
  @Query(
      """
      SELECT b.id AS id, b.kind AS kind, b.sourceFile AS sourceFile,
             b.ordersChanged AS ordersChanged, b.changesCount AS changesCount,
             b.ordersMatchedAfter AS ordersMatchedAfter, b.remakesAdded AS remakesAdded,
             b.createdBy AS createdBy, b.createdAt AS createdAt,
             b.revokedAt AS revokedAt, b.revokedBy AS revokedBy
      FROM RevenueHistoryBatch b
      WHERE b.jobId = :jobId
      ORDER BY b.createdAt DESC
      """)
  List<BatchSummary> findSummariesByJobId(@Param("jobId") UUID jobId);

  /** Đợt CHƯA thu hồi mới nhất của kỳ — chỉ đợt này được thu hồi (thu hồi theo thứ tự ngược). */
  @Query(
      """
      SELECT b.id FROM RevenueHistoryBatch b
      WHERE b.jobId = :jobId AND b.revokedAt IS NULL
      ORDER BY b.createdAt DESC LIMIT 1
      """)
  Optional<UUID> findLatestActiveId(@Param("jobId") UUID jobId);

  Optional<RevenueHistoryBatch> findByIdAndJobId(UUID id, UUID jobId);

  /** Thông tin tóm tắt 1 đợt (không kèm dữ liệu nén). */
  interface BatchSummary {
    UUID getId();

    RevenueHistoryKind getKind();

    String getSourceFile();

    int getOrdersChanged();

    int getChangesCount();

    int getOrdersMatchedAfter();

    int getRemakesAdded();

    String getCreatedBy();

    Instant getCreatedAt();

    Instant getRevokedAt();

    String getRevokedBy();
  }
}
