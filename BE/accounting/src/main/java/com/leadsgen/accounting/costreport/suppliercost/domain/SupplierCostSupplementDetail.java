package com.leadsgen.accounting.costreport.suppliercost.domain;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * 1 dòng của một lần import bổ sung vào đối soát giá vốn TỰ TÍNH — append-only, giữ cặp số cũ/mới
 * để xem lại và để THU HỒI. Dòng không đổi số KHÔNG được ghi.
 *
 * <p>Phạm vi 1 dòng phụ thuộc {@code kind} của batch:
 *
 * <ul>
 *   <li>{@code REPORT} → 1 LINE-ITEM mới (đủ order + package + 2 SKU + shipping seq, tức khoá của
 *       report). Tiền luôn do hệ thống TỰ TÍNH nên bổ sung report không bao giờ sửa số của dòng cũ:
 *       change type luôn {@code ADDED} và 5 cặp cột số để null — thu hồi là XOÁ dòng, không có "số
 *       cũ" nào để trả về.
 *   <li>{@code WORKSHOP} → 1 PACKAGE, 5 cặp cột số ánh xạ sang {@code base_cost / shipping_fee /
 *       label_fee / tax_cost / total_amount} của file invoice xưởng.
 * </ul>
 */
@Entity
@Table(name = "supplier_cost_supplement_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierCostSupplementDetail {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "batch_id", nullable = false)
  private UUID batchId;

  @Builder.Default
  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId = "";

  @Builder.Default
  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId = "";

  @Builder.Default
  @Column(name = "burger_sku", nullable = false, length = 64)
  private String burgerSku = "";

  @Builder.Default
  @Column(name = "sup_sku", nullable = false, length = 64)
  private String supSku = "";

  @Builder.Default
  @Column(name = "shipping_seq", nullable = false, length = 16)
  private String shippingSeq = "";

  @Enumerated(EnumType.STRING)
  @Column(name = "change_type", nullable = false, length = 16)
  private CostSupplementChangeType changeType;

  @Column(name = "old_base", precision = 18, scale = 4)
  private BigDecimal oldBase;

  @Column(name = "new_base", precision = 18, scale = 4)
  private BigDecimal newBase;

  @Column(name = "old_ship", precision = 18, scale = 4)
  private BigDecimal oldShip;

  @Column(name = "new_ship", precision = 18, scale = 4)
  private BigDecimal newShip;

  @Column(name = "old_label", precision = 18, scale = 4)
  private BigDecimal oldLabel;

  @Column(name = "new_label", precision = 18, scale = 4)
  private BigDecimal newLabel;

  @Column(name = "old_tax", precision = 18, scale = 4)
  private BigDecimal oldTax;

  @Column(name = "new_tax", precision = 18, scale = 4)
  private BigDecimal newTax;

  @Column(name = "old_total", precision = 18, scale = 4)
  private BigDecimal oldTotal;

  @Column(name = "new_total", precision = 18, scale = 4)
  private BigDecimal newTotal;

  /**
   * Invoice no. đi kèm số xưởng — không hiện ở dropdown (không phải giá) nhưng phải lưu để thu hồi
   * trả lại đúng như trước. Chỉ dùng cho {@code WORKSHOP}.
   */
  @Column(name = "old_invoice_no", length = 255)
  private String oldInvoiceNo;

  /** Xem {@link #oldInvoiceNo}. */
  @Column(name = "new_invoice_no", length = 255)
  private String newInvoiceNo;

  /** Trạng thái đối soát của package SAU khi áp số mới — để xem lại lần bổ sung đã cứu được gì. */
  @Enumerated(EnumType.STRING)
  @Column(name = "recon_status_after", length = 16)
  private SupplierReconStatus reconStatusAfter;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
