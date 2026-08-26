package com.leadsgen.accounting.costreport.suppliercost.domain;

import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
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
 * 1 lần import BỔ SUNG vào lần đối soát giá vốn TỰ TÍNH (Sale report bổ sung hoặc file invoice
 * xưởng) — phần đầu của lịch sử bổ sung. Chi tiết từng dòng nằm ở {@link
 * SupplierCostSupplementDetail}.
 *
 * <p>Lần nạp ĐẦU TIÊN của job KHÔNG ghi vào đây (xem thẳng bảng chi tiết đối soát là biết) — kể cả
 * file xưởng nạp kèm ngay lúc import, vì nó là một phần của lần chạy đầu.
 *
 * <p>Bảng RIÊNG với {@code cost_supplement_batches} của luồng Import report: hai luồng ghi hai bảng
 * record khác nhau và thu hồi theo hai cách khác nhau. Dùng lại {@link CostSupplementKind} vì ý
 * nghĩa y hệt.
 */
@Entity
@Table(name = "supplier_cost_supplement_batches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierCostSupplementBatch {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  /** Lần đối soát ({@code supplier_cost_import_jobs.id}) mà file này được bổ sung vào. */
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

  /** Số package bị ĐỔI SỐ XƯỞNG bởi lần bổ sung này (bổ sung report không đổi giá dòng cũ). */
  @Builder.Default
  @Column(name = "rows_updated", nullable = false)
  private int rowsUpdated = 0;

  /** Khác null = đã thu hồi, số đã trả về như trước lần bổ sung này. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
