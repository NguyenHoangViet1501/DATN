package com.leadsgen.accounting.costreport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
 * 1 lần import BỔ SUNG vào kỳ đối soát giá vốn (file report hoặc file xưởng) — phần đầu của lịch sử
 * bổ sung. Chi tiết từng dòng đổi giá nằm ở {@link CostSupplementDetail}.
 *
 * <p>Lần import ĐẦU TIÊN của kỳ KHÔNG ghi vào đây (xem thẳng bảng chi tiết đối soát là biết).
 */
@Entity
@Table(name = "cost_supplement_batches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CostSupplementBatch {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  /** Kỳ đối soát ({@code cost_import_jobs.id}) mà file này được bổ sung vào. */
  @Column(name = "import_job_id", nullable = false)
  private UUID importJobId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private CostSupplementKind kind;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** Số dòng (report) / package (xưởng) được TẠO MỚI bởi lần bổ sung này. */
  @Builder.Default
  @Column(name = "rows_added", nullable = false)
  private int rowsAdded = 0;

  /** Số dòng (report) / package (xưởng) bị ĐỔI GIÁ bởi lần bổ sung này. */
  @Builder.Default
  @Column(name = "rows_updated", nullable = false)
  private int rowsUpdated = 0;

  /** Khác null = đã thu hồi, giá đã trả về như trước lần bổ sung này. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
