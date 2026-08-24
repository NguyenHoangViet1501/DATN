package com.leadsgen.accounting.costreport.suppliercost.domain;

import com.leadsgen.accounting.costreport.domain.CostImportStatus;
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
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 1 lần đối soát giá vốn TỰ TÍNH: import Sale report (async) → tính giá theo bảng giá trả sup → áp
 * file invoice xưởng. Tách khỏi {@code cost_import_jobs} của luồng cũ.
 */
@Entity
@Table(name = "supplier_cost_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierCostImportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** Tên file invoice xưởng đã áp (null = chưa áp). */
  @Column(name = "workshop_file", length = 255)
  private String workshopFile;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private CostImportStatus status;

  @Builder.Default
  @Column(name = "rows_total", nullable = false)
  private int rowsTotal = 0;

  @Builder.Default
  @Column(name = "rows_imported", nullable = false)
  private int rowsImported = 0;

  @Builder.Default
  @Column(name = "rows_skipped", nullable = false)
  private int rowsSkipped = 0;

  /** Dòng không tra được giá trả sup (SKU lạ hoặc chưa có giá). */
  @Builder.Default
  @Column(name = "lines_missing_price", nullable = false)
  private int linesMissingPrice = 0;

  @Builder.Default
  @Column(name = "packages_total", nullable = false)
  private int packagesTotal = 0;

  @Builder.Default
  @Column(name = "packages_matched", nullable = false)
  private int packagesMatched = 0;

  @Builder.Default
  @Column(name = "packages_mismatch", nullable = false)
  private int packagesMismatch = 0;

  /** Package bị loại khỏi đối soát vì có dòng thiếu giá. */
  @Builder.Default
  @Column(name = "packages_missing_price", nullable = false)
  private int packagesMissingPrice = 0;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

  @Column(name = "workshop_applied_at")
  private Instant workshopAppliedAt;

  /** Đối soát đã chốt sổ? Danh sách tách 2 tab theo cờ này (như luồng Import report). */
  @Builder.Default
  @Column(nullable = false)
  private boolean completed = false;

  /** Mốc đánh dấu hoàn thành; NULL khi đưa lại tab chưa hoàn thành. */
  @Column(name = "completed_at")
  private Instant completedAt;

  /**
   * Xoá MỀM: ẩn khỏi danh sách nhưng giữ nguyên dòng đã tính để truy vết. Đối soát đã hoàn thành
   * KHÔNG xoá được.
   */
  @Builder.Default
  @Column(nullable = false)
  private boolean deleted = false;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  /** Số dòng khớp PackageID với file xưởng (null = chưa áp file nào). */
  @Column(name = "workshop_matched")
  private Integer workshopMatched;

  /** Số dòng report không tìm thấy trong file xưởng. */
  @Column(name = "workshop_unmatched")
  private Integer workshopUnmatched;

  /** PackageID dính nhiều invoice khác nhau — mỗi dòng 1 mục, để cảnh báo. */
  @Column(name = "workshop_conflicts", length = 4000)
  private String workshopConflicts;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @Column(name = "started_at")
  private Instant startedAt;

  @Column(name = "finished_at")
  private Instant finishedAt;

  @UpdateTimestamp private Instant updatedAt;
}
