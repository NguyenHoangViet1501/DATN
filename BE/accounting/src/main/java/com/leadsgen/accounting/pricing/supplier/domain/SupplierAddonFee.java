package com.leadsgen.accounting.pricing.supplier.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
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
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Phí dịch vụ thêm trả sup — LONG FORMAT: PRIORITY / ORDER_WITH_LABEL (cột "Label" của file trả
 * sup) có cặp 1st + adding; các dịch vụ 1 giá (Packing Slip, Gift Message, Sticker…, ProActive
 * Tracking) chỉ dùng {@code firstAmount}. Key suy động từ nhãn cột nên xưởng bật dịch vụ mới là lưu
 * được ngay.
 */
@Entity
@Table(name = "supplier_addon_fees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class SupplierAddonFee {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Column(name = "addon_type", nullable = false, length = 64)
  private String addonType;

  @Column(name = "first_amount", precision = 12, scale = 2)
  private BigDecimal firstAmount;

  @Column(name = "adding_amount", precision = 12, scale = 2)
  private BigDecimal addingAmount;

  /** Khoá window (= supplier_price_sheets.apply_from của cùng lần import). */
  @Column(name = "apply_from", nullable = false)
  private LocalDateTime applyFrom;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "batch_id")
  private UUID batchId;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
