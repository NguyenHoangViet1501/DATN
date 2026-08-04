package com.leadsgen.accounting.pricing.domain;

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

/** Job import giá bán async — lưu trạng thái + kết quả để client poll. */
@Entity
@Table(name = "price_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class PriceImportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** Nguồn giá của lần import (FACTORY|PROMOTION) — FE chỉ cho thu hồi job FACTORY. */
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", length = 16)
  private PriceSource priceSource;

  /** Mốc thu hồi: đã soft-delete (active=0) toàn bộ giá của batch này. NULL = chưa thu hồi. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

  /** Cửa sổ hiệu lực giá XƯỞNG của lần import (để hiển thị ở Lịch sử). NULL ở KM. */
  @Column(name = "apply_from")
  private java.time.LocalDateTime applyFrom;

  /** Hạn cuối window (tùy chọn); NULL = vô thời hạn. */
  @Column(name = "apply_to")
  private java.time.LocalDateTime applyTo;

  @Column(name = "location_id", length = 64)
  private String locationId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private PriceImportStatus status;

  @Builder.Default
  @Column(name = "rows_total", nullable = false)
  private int rowsTotal = 0;

  @Builder.Default
  @Column(name = "variants_priced", nullable = false)
  private int variantsPriced = 0;

  @Builder.Default
  @Column(name = "variants_created", nullable = false)
  private int variantsCreated = 0;

  @Builder.Default
  @Column(name = "products_created", nullable = false)
  private int productsCreated = 0;

  @Builder.Default
  @Column(name = "rows_skipped", nullable = false)
  private int rowsSkipped = 0;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

  @Column(name = "created_variants", length = 4000)
  private String createdVariants;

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
