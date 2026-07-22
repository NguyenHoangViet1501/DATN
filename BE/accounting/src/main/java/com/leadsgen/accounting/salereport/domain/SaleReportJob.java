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

/**
 * Job async lấy Sale report từ Oracle theo khoảng ngày. Query nặng (2-3 phút) → chạy nền, lưu kết
 * quả (result_json = headers + rows) để client poll rồi hiển thị/xuất CSV.
 */
@Entity
@Table(name = "sale_report_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaleReportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "from_date")
  private LocalDate fromDate;

  @Column(name = "to_date")
  private LocalDate toDate;

  @Enumerated(EnumType.STRING)
  @Builder.Default
  @Column(name = "query_type", nullable = false, length = 16)
  private SaleReportQueryType queryType = SaleReportQueryType.DATE_RANGE;

  @Builder.Default
  @Column(name = "package_count", nullable = false)
  private int packageCount = 0;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private SaleReportJobStatus status;

  @Builder.Default
  @Column(name = "row_count", nullable = false)
  private int rowCount = 0;

  @Builder.Default
  @Column(name = "col_count", nullable = false)
  private int colCount = 0;

  @Builder.Default
  @Column(nullable = false)
  private boolean truncated = false;

  /** headers + rows JSON — chỉ có khi SUCCEEDED. LONGTEXT (khớp migration, tránh @Lob→CLOB). */
  @Column(name = "result_json", columnDefinition = "longtext")
  private String resultJson;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Version
  @Column(nullable = false)
  private long version;

  @CreationTimestamp
  @Column(name = "created_at", updatable = false)
  private Instant createdAt;

  @Column(name = "started_at")
  private Instant startedAt;

  @Column(name = "finished_at")
  private Instant finishedAt;

  @UpdateTimestamp
  @Column(name = "updated_at")
  private Instant updatedAt;
}
