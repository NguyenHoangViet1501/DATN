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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

/** Giá 1 bậc (tier) cho 1 variant. UNIQUE(variant_id, tier_code). */
@Entity
@Table(name = "variant_tier_prices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class VariantTierPrice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Enumerated(EnumType.STRING)
  @Column(name = "tier_code", nullable = false, length = 16)
  private TierCode tierCode;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", nullable = false, length = 16)
  private PriceSource priceSource = PriceSource.FACTORY;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  /** Bản đang hiệu lực? Import mới chuyển bản cũ về false (soft-delete, giữ lịch sử). */
  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  /** Batch import (= price_import_jobs.id) tạo bản này — để truy ngược phiên bản giá đã dùng. */
  @Column(name = "batch_id")
  private UUID batchId;

  /**
   * Khóa WINDOW giá xưởng (= variant_price_sheets.apply_from của cùng lần import). FACTORY: nhiều
   * window cùng active/variant. NULL ở KM và bậc TIER_6 (TIER_6 là base, không theo window).
   */
  @Column(name = "apply_from")
  private java.time.LocalDateTime applyFrom;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
