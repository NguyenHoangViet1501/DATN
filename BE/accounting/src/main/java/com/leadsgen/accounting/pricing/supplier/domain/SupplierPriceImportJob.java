package com.leadsgen.accounting.pricing.supplier.domain;

import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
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
import java.time.LocalDateTime;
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
 * Job import bảng giá TRẢ SUP (async) — lưu trạng thái, cửa sổ hiệu lực và kết quả để client poll.
 * Tách khỏi {@code price_import_jobs} (giá bán) để lịch sử / thu hồi 2 loại giá độc lập nhau.
 */
@Entity
@Table(name = "supplier_price_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierPriceImportJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** START cửa sổ hiệu lực của lần import (bắt buộc khi submit). */
  @Column(name = "apply_from")
  private LocalDateTime applyFrom;

  /** END (tuỳ chọn); NULL = vô thời hạn. */
  @Column(name = "apply_to")
  private LocalDateTime applyTo;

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

  /** Mốc thu hồi: đã soft-delete (active=0) toàn bộ giá của batch này. NULL = chưa thu hồi. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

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
