package com.leadsgen.accounting.reconciliation.history.domain;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 1 đợt thay đổi kết quả của kỳ đối soát doanh thu (xem V121). Chỉ lưu các đơn có thay đổi: trạng
 * thái trước đợt ({@link #snapshot}) để thu hồi, và danh sách trước → sau ({@link #changes}) để xem.
 */
@Entity
@Table(name = "revenue_history_batches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class RevenueHistoryBatch {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private RevenueHistoryKind kind;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Column(name = "orders_changed", nullable = false)
  private int ordersChanged;

  @Column(name = "changes_count", nullable = false)
  private int changesCount;

  @Column(name = "orders_matched_after", nullable = false)
  private int ordersMatchedAfter;

  @Column(name = "remakes_added", nullable = false)
  private int remakesAdded;

  /** gzip JSON — trạng thái trước đợt của các đơn thay đổi (xem RevenueSnapshotCodec). */
  @Lob
  @Basic(fetch = FetchType.LAZY)
  @Column(nullable = false, columnDefinition = "LONGBLOB")
  private byte[] snapshot;

  /** gzip JSON — danh sách thay đổi trước → sau. */
  @Lob
  @Basic(fetch = FetchType.LAZY)
  @Column(nullable = false, columnDefinition = "LONGBLOB")
  private byte[] changes;

  @Column(name = "created_by", length = 255)
  private String createdBy;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "revoked_by", length = 255)
  private String revokedBy;

  @Version private Long version;

  @CreationTimestamp
  @Column(name = "created_at", updatable = false)
  private Instant createdAt;
}
