package com.leadsgen.accounting.salereport.domain;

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

/** Job import Sale report async — lưu trạng thái + kết quả để client poll. */
@Entity
@Table(name = "sale_report_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaleReportImportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private SaleReportImportStatus status;

  @Builder.Default
  @Column(name = "rows_total", nullable = false)
  private int rowsTotal = 0;

  @Builder.Default
  @Column(name = "rows_imported", nullable = false)
  private int rowsImported = 0;

  @Builder.Default
  @Column(name = "rows_skipped", nullable = false)
  private int rowsSkipped = 0;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

  /** Kế toán đã bấm "Hoàn thành đối soát" → chuyển sang tab đã hoàn thành. Mặc định false. */
  @Builder.Default
  @Column(nullable = false)
  private boolean completed = false;

  @Column(name = "completed_at")
  private Instant completedAt;

  /**
   * Xoá mềm lần đối soát (report import sai/không cần nữa): true → ẩn khỏi danh sách, dữ liệu import
   * vẫn giữ để truy vết. Đối soát đã {@link #completed} thì KHÔNG xoá được.
   */
  @Builder.Default
  @Column(nullable = false)
  private boolean deleted = false;

  @Column(name = "deleted_at")
  private Instant deletedAt;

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
