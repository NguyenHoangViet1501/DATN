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

/** Giá ship theo (method, zone) với cặp 1st/adding. UNIQUE(variant_id, method, zone). */
@Entity
@Table(name = "variant_shipping_prices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class VariantShippingPrice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private ShippingMethod method;

  /** Zone key động theo file: US / US_STATE / WW / C_&lt;codes&gt; (nhóm country). */
  @Column(nullable = false, length = 255)
  private String zone;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", nullable = false, length = 16)
  private PriceSource priceSource = PriceSource.FACTORY;

  @Column(name = "first_amount", precision = 12, scale = 2)
  private BigDecimal firstAmount;

  @Column(name = "adding_amount", precision = 12, scale = 2)
  private BigDecimal addingAmount;

  /** Bản đang hiệu lực? Import mới chuyển bản cũ về false (soft-delete, giữ lịch sử). */
  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  /** Batch import (= price_import_jobs.id) tạo bản này — để truy ngược phiên bản giá đã dùng. */
  @Column(name = "batch_id")
  private UUID batchId;

  /**
   * Khóa WINDOW giá xưởng (= variant_price_sheets.apply_from của cùng lần import). FACTORY: nhiều
   * window cùng active/variant. NULL ở KM.
   */
  @Column(name = "apply_from")
  private java.time.LocalDateTime applyFrom;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
