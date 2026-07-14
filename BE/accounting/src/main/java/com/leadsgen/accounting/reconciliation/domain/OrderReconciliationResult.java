package com.leadsgen.accounting.reconciliation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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

/**
 * Snapshot kết quả đối soát doanh thu 1 order trong 1 lần import (job). Tính & ghi ngay sau khi
 * import → đóng băng kết quả (đổi giá sau này không ảnh hưởng). 1 dòng = 1 order. KHÔNG lưu chi
 * tiết line (xem live qua endpoint reconcile khi cần).
 */
@Entity
@Table(name = "order_reconciliation_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class OrderReconciliationResult {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  @Column(name = "seller_id", length = 64)
  private String sellerId;

  @Column(name = "seller_tier")
  private Integer sellerTier;

  @Column(name = "partner_name", length = 255)
  private String partnerName;

  @Column(name = "payment_date")
  private LocalDateTime paymentDate;

  @Column(name = "seller_paid_system", precision = 12, scale = 2)
  private BigDecimal sellerPaidSystem;

  @Column(name = "self_total", precision = 12, scale = 2)
  private BigDecimal selfTotal;

  @Column(name = "base_self", precision = 12, scale = 2)
  private BigDecimal baseSelf;

  /**
   * Base hệ thống (Σ system_base_cost của các dòng) — để so từng phần: base_diff = base_self − này.
   */
  @Column(name = "base_system", precision = 12, scale = 2)
  private BigDecimal baseSystem;

  @Column(name = "ship_self", precision = 12, scale = 2)
  private BigDecimal shipSelf;

  /** Ship hệ thống (Σ system_shipping_fee) — để so từng phần: ship_diff = ship_self − này. */
  @Column(name = "ship_system", precision = 12, scale = 2)
  private BigDecimal shipSystem;

  @Column(name = "scan_self", precision = 12, scale = 2)
  private BigDecimal scanSelf;

  /**
   * Thuế tự tính (EU/IOSS = rate × (base + ship)); đã cộng vào {@code selfTotal}. NULL khi
   * MISSING_PRICE.
   */
  @Column(name = "tax_self", precision = 12, scale = 2)
  private BigDecimal taxSelf;

  /** Tax hệ thống (Σ system_tax) — để so từng phần: tax_diff = tax_self − này. */
  @Column(name = "tax_system", precision = 12, scale = 2)
  private BigDecimal taxSystem;

  /** Tổng discount (Σ DISCOUNT các dòng) của order — đã trừ vào {@code buyerPaidSelf}. */
  @Column(name = "discount", precision = 12, scale = 2)
  private BigDecimal discount;

  /** Buyer paid tính CUỐI CÙNG = base+ship+tax+scan − discount. */
  @Column(name = "buyer_paid_self", precision = 12, scale = 2)
  private BigDecimal buyerPaidSelf;

  @Column(name = "buyer_paid_actual", precision = 12, scale = 2)
  private BigDecimal buyerPaidActual;

  @Column(precision = 12, scale = 2)
  private BigDecimal diff;

  @Column(nullable = false, length = 16)
  private String status;

  /**
   * Ghi chú đối soát (mặc định "state: not processed" cho đơn seller-paid-only; sửa tay được —
   * KHÔNG dùng làm cờ logic).
   */
  @Column(length = 255)
  private String note;

  /**
   * Cờ "đối soát theo seller_paid": đơn có state(report)=not processed & buyer_paid=0 → chỉ so
   * seller_paid tổng đơn với amount payment_history, BỎ đối soát base/ship. Tính từ report lúc ghi
   * snapshot (KHÔNG suy từ note).
   */
  @Builder.Default
  @Column(name = "seller_paid_only", nullable = false)
  private boolean sellerPaidOnly = false;

  /**
   * Rule tier6: tổng chênh T6→T0 (Σ (giá tier0 − giá tier6) × qty) của order. Dùng để đối soát
   * "khớp khi chênh tier0 đúng bằng cashback tier6" và trừ khỏi tổng lệch toàn report. NULL nếu
   * order không phải seller tier6 (hoặc không tính được giá tier0).
   */
  @Column(name = "tier_diff_t6_t0", precision = 12, scale = 2)
  private BigDecimal tierDiffT6T0;

  /** Seller tier đã được sửa tay (import file sửa đối soát, đổi cột Seller tier) → FE hiện icon ✎. */
  @Builder.Default
  @Column(name = "tier_edited", nullable = false)
  private boolean tierEdited = false;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
