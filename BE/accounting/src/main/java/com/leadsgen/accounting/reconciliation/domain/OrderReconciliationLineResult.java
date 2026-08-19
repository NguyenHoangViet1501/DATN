package com.leadsgen.accounting.reconciliation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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

/**
 * Snapshot đối soát theo TỪNG DÒNG line-item của 1 job (child của job, giữ lịch sử từng lần
 * import). Hiển thị giống bảng tính kế toán: mỗi dòng có base/ship/scan/tổng tự tính riêng. Ship
 * dòng theo quy tắc per-line (1 dòng "first" của shipping group tính phí đầu, còn lại adding).
 */
@Entity
@Table(name = "order_reconciliation_line_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class OrderReconciliationLineResult {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId;

  @Column(name = "shipping_seq", nullable = false, length = 16)
  private String shippingSeq;

  @Column(nullable = false, length = 128)
  private String sku;

  @Column private Integer qty;

  @Column(name = "base_self", precision = 12, scale = 2)
  private BigDecimal baseSelf;

  /**
   * Phần phí in (FRONT_BACK + SLEEVE) của dòng = print/đơn vị × qty. {@code baseSelf} đã GỒM phần
   * này.
   */
  @Column(name = "print_self", precision = 12, scale = 2)
  private BigDecimal printSelf;

  @Column(name = "ship_self", precision = 12, scale = 2)
  private BigDecimal shipSelf;

  @Column(name = "scan_self", precision = 12, scale = 2)
  private BigDecimal scanSelf;

  /**
   * Thuế tự tính dòng (EU/IOSS = rate × (base + ship) per-line). Đã gồm trong {@code lineTotal}.
   */
  @Column(name = "tax_self", precision = 12, scale = 2)
  private BigDecimal taxSelf;

  /** Phần PHỤ PHÍ tax cố định (Spire/Helia) trong {@code taxSelf}; VAT tính = taxSelf − phần này. */
  @Column(name = "tax_surcharge_self", precision = 12, scale = 2)
  private BigDecimal taxSurchargeSelf;

  /**
   * Discount áp cho dòng. NULL = dùng số GỐC của report ({@code sale_report_records.discount});
   * có giá trị = kế toán đã sửa tay trên file "đơn chưa khớp". Số tuyệt đối (không phải %), trừ vào
   * buyer paid và vào cơ sở tính thuế {@code rate × (base + ship − discount)}.
   */
  @Column(name = "discount_self", precision = 12, scale = 2)
  private BigDecimal discountSelf;

  @Column(name = "line_total", precision = 12, scale = 2)
  private BigDecimal lineTotal;

  @Column(nullable = false)
  private boolean priced;

  /** Dòng đã được kế toán sửa tay (import file sửa đối soát) — số khác giá hệ thống tự tính. */
  @Builder.Default
  @Column(name = "manually_edited", nullable = false)
  private boolean manuallyEdited = false;

  /** Từng field đã sửa tay (để FE hiện icon ✎ đúng cột base/ship/tax/scan đã sửa). */
  @Builder.Default
  @Column(name = "base_edited", nullable = false)
  private boolean baseEdited = false;

  @Builder.Default
  @Column(name = "ship_edited", nullable = false)
  private boolean shipEdited = false;

  @Builder.Default
  @Column(name = "tax_edited", nullable = false)
  private boolean taxEdited = false;

  @Builder.Default
  @Column(name = "scan_edited", nullable = false)
  private boolean scanEdited = false;

  @Builder.Default
  @Column(name = "discount_edited", nullable = false)
  private boolean discountEdited = false;

  /** batch_id giá XƯỞNG (price_import_jobs.id) đã dùng khi tính dòng — truy ngược phiên bản giá. */
  @Column(name = "factory_batch_id")
  private UUID factoryBatchId;

  /** batch_id giá KHUYẾN MÃI đã dùng khi tính dòng (NULL nếu variant không có KM). */
  @Column(name = "promotion_batch_id")
  private UUID promotionBatchId;

  @Column(length = 255)
  private String note;

  @Column(name = "tier_diff_t6_t0", precision = 12, scale = 2)
  private BigDecimal tierDiffT6T0;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
