package com.leadsgen.accounting.product.domain;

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
 * Job "Update sản phẩm" async — lưu trạng thái + kết quả để client poll (mirror
 * SaleReportImportJob).
 */
@Entity
@Table(name = "product_update_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ProductUpdateJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private ProductUpdateStatus status;

  @Builder.Default
  @Column(name = "rows_total", nullable = false)
  private int rowsTotal = 0;

  @Builder.Default
  @Column(name = "variants_created", nullable = false)
  private int variantsCreated = 0;

  @Builder.Default
  @Column(name = "variants_updated", nullable = false)
  private int variantsUpdated = 0;

  @Builder.Default
  @Column(name = "variants_unchanged", nullable = false)
  private int variantsUnchanged = 0;

  @Builder.Default
  @Column(name = "products_created", nullable = false)
  private int productsCreated = 0;

  @Builder.Default
  @Column(name = "categories_created", nullable = false)
  private int categoriesCreated = 0;

  @Builder.Default
  @Column(name = "locations_created", nullable = false)
  private int locationsCreated = 0;

  @Builder.Default
  @Column(name = "locations_updated", nullable = false)
  private int locationsUpdated = 0;

  @Builder.Default
  @Column(name = "rows_skipped", nullable = false)
  private int rowsSkipped = 0;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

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
