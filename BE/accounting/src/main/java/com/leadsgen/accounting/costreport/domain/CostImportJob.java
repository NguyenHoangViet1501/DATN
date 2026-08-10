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
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Job import giá vốn async — lưu trạng thái + kết quả để client poll. */
@Entity
@Table(name = "cost_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CostImportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /**
   * Loại lần import — xem {@link CostImportJobKind}. Mặc định {@code COST_RECON} để job cũ và mọi
   * nơi tạo job không khai báo gì vẫn là lần đối soát giá vốn như trước.
   */
  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private CostImportJobKind kind = CostImportJobKind.COST_RECON;

  /**
   * Tháng đã chọn lúc import (lưu ngày 01 của tháng). Chỉ có nghĩa với {@code kind =
   * MONTHLY_INVOICE}; null với lần đối soát giá vốn thường.
   */
  @Column(name = "invoice_month")
  private LocalDate invoiceMonth;

  /** Lần cuối bấm nút "Fill hoá đơn"; null = chưa fill. */
  @Column(name = "invoice_filled_at")
  private Instant invoiceFilledAt;

  /** Số dòng bị LOẠI vì {@code order_date} không thuộc tháng đã chọn (chỉ MONTHLY_INVOICE). */
  @Builder.Default
  @Column(name = "rows_out_of_month", nullable = false)
  private int rowsOutOfMonth = 0;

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

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

  // ----- Kết quả áp file XƯỞNG khi import kèm cùng lúc (null = không kèm file xưởng) -----

  @Column(name = "workshop_total")
  private Integer workshopTotal;

  @Column(name = "workshop_matched")
  private Integer workshopMatched;

  @Column(name = "workshop_unmatched")
  private Integer workshopUnmatched;

  /**
   * Cảnh báo "PackageID đã đối soát với invoice khác", mỗi dòng 1 cảnh báo (newline). null = không.
   */
  @Column(name = "workshop_conflicts", length = 4000)
  private String workshopConflicts;

  /** Đánh dấu đối soát đã hoàn thành → tách tab đã/chưa hoàn thành ở FE. */
  @Builder.Default
  @Column(nullable = false)
  private boolean completed = false;

  @Column(name = "completed_at")
  private Instant completedAt;

  /**
   * Xoá mềm lần đối soát (report import sai/không cần nữa): true → ẩn khỏi danh sách, dữ liệu
   * import vẫn giữ để truy vết. Đối soát đã {@link #completed} thì KHÔNG xoá được.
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
