package com.leadsgen.accounting.costreport.suppliercost.domain;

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
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 1 line-item của lần đối soát giá vốn TỰ TÍNH: dữ kiện đơn (lấy từ Sale report như bên doanh thu)
 * + số TỰ TÍNH theo bảng giá trả sup + số XƯỞNG báo theo package + chênh lệch.
 *
 * <p>Các số theo package ({@code pkg_self_*}, số xưởng, {@code *_diff}, {@code recon_status}) LẶP
 * trên mọi dòng của package — giống luồng giá vốn cũ, để hiển thị và lọc theo dòng không phải join.
 */
@Entity
@Table(name = "supplier_cost_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierCostRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "import_job_id", nullable = false)
  private UUID importJobId;

  // ----- khoá line-item -----
  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  @Builder.Default
  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId = "";

  @Builder.Default
  @Column(name = "shipping_seq", nullable = false, length = 16)
  private String shippingSeq = "";

  @Column(nullable = false, length = 64)
  private String sku;

  @Column(name = "ff_sku", length = 64)
  private String ffSku;

  /**
   * Trạng thái đơn BÊN REPORT (cột STATE, giữ nguyên văn kể cả "not proccesed" viết sai). CHỈ để
   * hiển thị/lọc — giá vốn không đổi số theo trạng thái này.
   */
  @Column(length = 32)
  private String state;

  // ----- dữ kiện để tính -----
  @Column(name = "variant_id", length = 64)
  private String variantId;

  @Column(name = "location_id", length = 64)
  private String locationId;

  /** Tag xưởng → chọn công thức tính (mỗi xưởng một calculator). */
  @Column(name = "workshop_tag", length = 64)
  private String workshopTag;

  @Builder.Default
  @Column(nullable = false)
  private int qty = 1;

  @Builder.Default
  @Column(name = "side_front", nullable = false)
  private int sideFront = 0;

  @Builder.Default
  @Column(name = "side_back", nullable = false)
  private int sideBack = 0;

  @Builder.Default
  @Column(name = "side_other", nullable = false)
  private int sideOther = 0;

  @Builder.Default
  @Column(name = "svc_priority", nullable = false)
  private boolean svcPriority = false;

  @Builder.Default
  @Column(name = "svc_label", nullable = false)
  private boolean svcLabel = false;

  @Builder.Default
  @Column(name = "svc_proactive", nullable = false)
  private boolean svcProactive = false;

  @Column(length = 64)
  private String country;

  @Column(name = "add_state", length = 64)
  private String addState;

  @Column(name = "shipping_method", length = 32)
  private String shippingMethod;

  @Column(name = "shipping_group", length = 64)
  private String shippingGroup;

  @Column(name = "payment_date")
  private LocalDateTime paymentDate;

  @Column(name = "accepted_date")
  private LocalDateTime acceptedDate;

  /**
   * Cờ thuế của dòng report, giữ lại để TÍNH LẠI theo đợt giá khác mà không cần file report gốc.
   * NULL = dòng import trước khi có 2 cột này (tầng tính lại tự đoán và báo số dòng đã đoán).
   */
  @Column(name = "ioss_exempt")
  private Boolean iossExempt;

  @Column(name = "report_has_tax")
  private Boolean reportHasTax;

  /** Mã seller của đơn — cần cho nhánh miễn VAT khi tính lại theo đợt giá khác. */
  @Column(name = "seller_id", length = 64)
  private String sellerId;

  // ----- số TỰ TÍNH theo bảng giá trả sup -----
  @Column(name = "self_base", precision = 18, scale = 4)
  private BigDecimal selfBase;

  @Column(name = "self_print", precision = 18, scale = 4)
  private BigDecimal selfPrint;

  @Column(name = "self_priority", precision = 18, scale = 4)
  private BigDecimal selfPriority;

  @Column(name = "self_ship", precision = 18, scale = 4)
  private BigDecimal selfShip;

  /** Đã gồm ProActive (xưởng nào có giá thì cộng vào label). */
  @Column(name = "self_label", precision = 18, scale = 4)
  private BigDecimal selfLabel;

  @Column(name = "self_proactive", precision = 18, scale = 4)
  private BigDecimal selfProactive;

  @Column(name = "self_tax", precision = 18, scale = 4)
  private BigDecimal selfTax;

  @Column(name = "self_total", precision = 18, scale = 4)
  private BigDecimal selfTotal;

  @Builder.Default
  @Column(nullable = false)
  private boolean priced = false;

  @Column(name = "missing_reason", length = 255)
  private String missingReason;

  // ----- số XƯỞNG (file invoice, theo package) -----
  @Column(length = 128)
  private String partner;

  @Column(name = "base_cost", precision = 18, scale = 4)
  private BigDecimal baseCost;

  @Column(name = "shipping_fee", precision = 18, scale = 4)
  private BigDecimal shippingFee;

  @Column(name = "label_fee", precision = 18, scale = 4)
  private BigDecimal labelFee;

  @Column(name = "tax_cost", precision = 18, scale = 4)
  private BigDecimal taxCost;

  @Column(name = "total_amount", precision = 18, scale = 4)
  private BigDecimal totalAmount;

  @Column(name = "invoice_no", length = 128)
  private String invoiceNo;

  /**
   * Package có ở CẢ sheet invoice VÀ sheet refund của file xưởng — đã trả tiền rồi được hoàn lại
   * nên KHÔNG đối soát nữa (5 chênh lệch = 0, trạng thái MATCHED). Lặp trên mọi dòng của package.
   */
  @Builder.Default
  @Column(name = "paid_and_refunded", nullable = false)
  private boolean paidAndRefunded = false;

  /**
   * Tiền HOÀN của package theo file xưởng (tổng "Total amount" ở sheet REFUND); null = package
   * không có ở sheet refund. Lưu riêng vì package "đã trả và refund" mang số sheet INVOICE ở {@link
   * #totalAmount}.
   */
  @Column(name = "refund_total_amount", precision = 18, scale = 4)
  private BigDecimal refundTotalAmount;

  /**
   * Ghi chú theo package: hệ thống tự ghi nhãn refund khi áp file xưởng, kế toán sửa/xoá được. CHỈ
   * là nhãn để đọc/lọc — mọi phép tính đọc {@link #paidAndRefunded} / {@link #refundTotalAmount}.
   */
  @Column(length = 1000)
  private String note;

  // ----- tổng tự tính theo package + chênh lệch -----
  @Column(name = "pkg_self_base", precision = 18, scale = 4)
  private BigDecimal pkgSelfBase;

  @Column(name = "pkg_self_ship", precision = 18, scale = 4)
  private BigDecimal pkgSelfShip;

  @Column(name = "pkg_self_label", precision = 18, scale = 4)
  private BigDecimal pkgSelfLabel;

  @Column(name = "pkg_self_tax", precision = 18, scale = 4)
  private BigDecimal pkgSelfTax;

  @Column(name = "pkg_self_total", precision = 18, scale = 4)
  private BigDecimal pkgSelfTotal;

  @Column(name = "base_diff", precision = 18, scale = 4)
  private BigDecimal baseDiff;

  @Column(name = "ship_diff", precision = 18, scale = 4)
  private BigDecimal shipDiff;

  @Column(name = "label_diff", precision = 18, scale = 4)
  private BigDecimal labelDiff;

  @Column(name = "tax_diff", precision = 18, scale = 4)
  private BigDecimal taxDiff;

  @Column(name = "total_diff", precision = 18, scale = 4)
  private BigDecimal totalDiff;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "recon_status", nullable = false, length = 16)
  private SupplierReconStatus reconStatus = SupplierReconStatus.NO_INFO;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
