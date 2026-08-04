package com.leadsgen.accounting.costreport.domain;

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
 * 1 dòng CÓ ĐỔI GIÁ trong 1 lần import bổ sung — append-only, giữ cặp giá cũ/mới để xem lại và để
 * THU HỒI. Dòng không đổi giá KHÔNG được ghi.
 *
 * <p>Phạm vi 1 dòng phụ thuộc {@link CostSupplementBatch#getKind()}: {@code REPORT} → 1 LINE-ITEM
 * (đủ order + package + 2 SKU + shipping seq, tức khoá upsert của report); {@code WORKSHOP} → 1
 * PACKAGE (chỉ {@code packageId}, các cột khoá khác để rỗng).
 *
 * <p>5 cặp cột giá dùng chung cho 2 kind: {@code REPORT} ánh xạ sang {@code sup_cost /
 * sup_shipping_fee / sup_label_cost / sup_tax_cost} (không có cột tổng nên {@code total} luôn
 * null);
 * {@code WORKSHOP} ánh xạ sang {@code base_cost / shipping_fee / label_fee / tax_cost /
 * total_amount}.
 */
@Entity
@Table(name = "cost_supplement_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CostSupplementDetail {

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

  /** Chỉ dùng cho {@code WORKSHOP} — file report không có cột tổng. */
  @Column(name = "old_total", precision = 18, scale = 4)
  private BigDecimal oldTotal;

  /** Xem {@link #oldTotal}. */
  @Column(name = "new_total", precision = 18, scale = 4)
  private BigDecimal newTotal;

  /**
   * "Ship trả bởi" — không phải cột giá nhưng quyết định có lấy phí ship bên CMS hay không, nên đổi
   * giá trị này là đổi kết quả đối soát. Chỉ dùng cho {@code REPORT}.
   */
  @Column(name = "old_shipping_paid_by", length = 32)
  private String oldShippingPaidBy;

  /** Xem {@link #oldShippingPaidBy}. */
  @Column(name = "new_shipping_paid_by", length = 32)
  private String newShippingPaidBy;

  /**
   * Partner + Invoice no. của file xưởng: KHÔNG hiển thị ở dropdown (không phải giá) nhưng phải lưu
   * để thu hồi trả lại đúng như trước. Chỉ dùng cho {@code WORKSHOP}.
   */
  @Column(name = "old_partner", length = 255)
  private String oldPartner;

  /** Xem {@link #oldPartner}. */
  @Column(name = "new_partner", length = 255)
  private String newPartner;

  /** Xem {@link #oldPartner}. */
  @Column(name = "old_invoice_no", length = 255)
  private String oldInvoiceNo;

  /** Xem {@link #oldPartner}. */
  @Column(name = "new_invoice_no", length = 255)
  private String newInvoiceNo;

  /** Trạng thái đối soát của package SAU khi áp giá mới. */
  @Enumerated(EnumType.STRING)
  @Column(name = "recon_status_after", length = 16)
  private ReconStatus reconStatusAfter;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
