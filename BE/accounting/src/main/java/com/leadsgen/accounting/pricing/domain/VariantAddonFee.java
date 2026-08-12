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
 * Phí dịch vụ thêm (Additional Service). Priority/Order-with-Label dùng cả first/adding; ProActive
 * Tracking chỉ first_amount. UNIQUE(variant_id, addon_type).
 */
@Entity
@Table(name = "variant_addon_fees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class VariantAddonFee {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  /**
   * Key long-format suy từ nhãn cột file giá — xem {@link AddonType} cho các key code tham chiếu.
   */
  @Column(name = "addon_type", nullable = false, length = 64)
  private String addonType;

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
