package com.leadsgen.accounting.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Variant cụ thể (màu thật + size) — nguồn hệ thống: S_SKU, S_SIZE_NAME, S_COLOR_NAME, S_ID_1.
 * {@code sku} map trực tiếp với BURGER_SKU trong sale report. KHÔNG chứa "All color".
 */
@Entity
@Table(name = "product_variants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ProductVariant {

  /** Giữ nguyên S_ID_1 gốc (không tự sinh), giống cách map id của location. */
  @Id
  @Column(length = 64)
  private String id;

  /** Loose ref tới products.shortcode (không FK, shortcode không unique). */
  @Column(name = "product_shortcode", nullable = false, length = 64)
  private String productShortcode;

  /** Loose ref tới locations.id (không FK). */
  @Column(name = "location_id", length = 64)
  private String locationId;

  @Column(nullable = false, length = 64)
  private String sku;

  @Column(length = 32)
  private String sizeName;

  @Column(length = 64)
  private String colorName;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
