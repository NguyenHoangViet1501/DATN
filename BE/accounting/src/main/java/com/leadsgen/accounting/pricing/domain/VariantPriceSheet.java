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

/**
 * Header giá bán 1-1 với 1 variant: point, markup, tax, shipping group + audit nguồn import. Loose
 * ref tới product_variants.id / locations.id (không FK).
 */
@Entity
@Table(name = "variant_price_sheets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class VariantPriceSheet {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Column(name = "location_id", length = 64)
  private String locationId;

  @Column(name = "product_shortcode", nullable = false, length = 64)
  private String productShortcode;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", nullable = false, length = 16)
  private PriceSource priceSource = PriceSource.FACTORY;

  @Column(precision = 8, scale = 4)
  private BigDecimal point;

  @Column(name = "markup_rate", precision = 8, scale = 4)
  private BigDecimal markupRate;

  @Column(length = 64)
  private String tax;

  @Column(name = "shipping_group", length = 32)
  private String shippingGroup;

  /**
   * Ngày hiệu lực giá MERGED (người import nhập). File mới hơn ghi đè SKU trùng. NULL ở FACTORY/KM.
   */
  @Column(name = "date_version")
  private java.time.LocalDate dateVersion;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /**
   * Cửa sổ hiệu lực: với FACTORY là START (bắt buộc) của 1 window giá xưởng — nhiều window cùng
   * active/variant, đối soát chọn theo payment_date. Với KM đọc từ note "Apply from". NULL = không
   * giới hạn ngày (áp như cũ). DATETIME (chính xác đến giờ).
   */
  @Column(name = "apply_from")
  private java.time.LocalDateTime applyFrom;

  /**
   * Hạn cuối (END, tùy chọn). NULL (mà apply_from != null) = từ apply_from trở đi, không hạn cuối.
   */
  @Column(name = "apply_to")
  private java.time.LocalDateTime applyTo;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  /** Batch import (= price_import_jobs.id) tạo bản này — để truy ngược phiên bản giá đã dùng. */
  @Column(name = "batch_id")
  private UUID batchId;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
