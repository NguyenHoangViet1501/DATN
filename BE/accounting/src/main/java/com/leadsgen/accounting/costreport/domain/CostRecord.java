package com.leadsgen.accounting.costreport.domain;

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
 * Dòng giá vốn (line-item) từ file Sale report — chỉ giữ 6 cột phục vụ đối soát giá vốn. Upsert
 * theo khóa nghiệp vụ (import_job_id, order_id, package_id, burger_sku, sup_sku) → re-import
 * idempotent trong cùng job.
 */
@Entity
@Table(name = "cost_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CostRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  @Builder.Default
  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId = "";

  @Column(name = "burger_sku", nullable = false, length = 64)
  private String burgerSku;

  @Builder.Default
  @Column(name = "sup_sku", nullable = false, length = 64)
  private String supSku = "";

  /**
   * Trạng thái đơn BÊN REPORT — cột {@code STATE}, lưu nguyên văn (kể cả "not proccesed" viết sai
   * trong report).
   *
   * <p>KHÔNG lẫn với {@link #reconStatus}: đây là trạng thái của đơn do report ghi, còn {@code
   * reconStatus} là trạng thái ĐỐI SOÁT do mình suy ra từ chênh lệch. CHỈ để hiển thị/xuất file —
   * không tham gia phép tính đối soát nào. null = file report không có cột đó, hoặc dòng import
   * trước khi bổ sung cột này.
   */
  @Column(length = 32)
  private String state;

  /**
   * Số lượng + số mặt in của line-item, lấy NGUYÊN từ Sale report (Quantity/Side/Front/Back/Other
   * Sides; định dạng cũ QUANTITY/SIDE/FRONT/BACK/OTHER_SIDES).
   *
   * <p>CHỈ để hiển thị và xuất file — KHÔNG tham gia phép tính đối soát nào. null = file report
   * không có cột đó, hoặc dòng import trước khi bổ sung 5 cột này.
   */
  private Integer quantity;

  /** Xem {@link #quantity}. */
  private Integer side;

  /** Xem {@link #quantity}. */
  private Integer front;

  /** Xem {@link #quantity}. */
  private Integer back;

  /** Xem {@link #quantity}. */
  @Column(name = "other_sides")
  private Integer otherSides;

  /** Nước nhận hàng (report, cột COUNTRY) — hiển thị để đối chiếu phí ship theo tuyến. */
  @Column(length = 64)
  private String country;

  /** Phương thức ship (report, cột S_SHIPPING_METHOD). */
  @Column(name = "shipping_method", length = 32)
  private String shippingMethod;

  /** Giá trị thô cột "Shipping Paid By" (file mới) / {@code S_SHIPPING_PAID_BY} (file cũ). */
  @Column(name = "shipping_paid_by", length = 32)
  private String shippingPaidBy;

  /**
   * Có lấy phí ship BÊN CMS vào đối soát hay không — TRUE khi ô paid-by rỗng hoặc là PARTNER. FALSE
   * thì bỏ phí ship của report, nhưng số ship BÊN XƯỞNG vẫn giữ nguyên để lộ ra ở chênh lệch (cột
   * paid-by do hệ thống mình fill, có thể fill sai; tiền là xưởng báo về). Mặc định TRUE để file
   * không có cột paid-by giữ nguyên hành vi cũ.
   */
  @Builder.Default
  @Column(name = "count_shipping_fee", nullable = false)
  private boolean countShippingFee = true;

  /** Phân biệt 2 kiện cùng (order, package, burger_sku, sup_sku) — nằm trong khóa upsert. */
  @Builder.Default
  @Column(name = "shipping_seq", nullable = false, length = 16)
  private String shippingSeq = "";

  @Column(name = "sup_cost", precision = 18, scale = 4)
  private BigDecimal supCost;

  @Column(name = "sup_shipping_fee", precision = 18, scale = 4)
  private BigDecimal supShippingFee;

  /** Label cost CMS per-line (report SUP_LABEL_COST). */
  @Column(name = "sup_label_cost", precision = 18, scale = 4)
  private BigDecimal supLabelCost;

  /** Tax cost CMS per-line (report SUP_TAX_COST). */
  @Column(name = "sup_tax_cost", precision = 18, scale = 4)
  private BigDecimal supTaxCost;

  /** Payment date từ file report (cột PAYMENT_DATE) — dùng để hiển thị + lọc theo ngày. */
  @Column(name = "payment_date")
  private LocalDateTime paymentDate;

  /**
   * Ngày TẠO đơn từ file report (cột {@code D_ORDER} / {@code "Created Date"}) — khác {@link
   * #paymentDate} là ngày thanh toán. CHỈ lưu để đối chiếu, không lọc và không tính toán. null =
   * file không có cột, ô trống, hoặc dòng import trước khi bổ sung cột này.
   */
  @Column(name = "order_date")
  private LocalDateTime orderDate;

  /**
   * Ngày đơn được DUYỆT từ file report (cột {@code D_ACCEPTED} / {@code "Date Accepted"}).
   *
   * <p>Import invoice theo tháng LỌC đơn theo cột này (chỉ giữ đơn được duyệt trong tháng đã chọn);
   * ngoài ra chỉ để hiển thị, KHÔNG tham gia phép tính đối soát nào. null = file không có cột, ô
   * trống, hoặc dòng import trước khi bổ sung cột này.
   */
  @Column(name = "accepted_date")
  private LocalDateTime acceptedDate;

  // ----- Dữ liệu XƯỞNG (file template) — bổ sung sau, khớp theo PackageID -----

  @Column(name = "partner", length = 128)
  private String partner;

  @Column(name = "base_cost", precision = 18, scale = 4)
  private BigDecimal baseCost;

  @Column(name = "shipping_fee", precision = 18, scale = 4)
  private BigDecimal shippingFee;

  /** Label fee xưởng theo package (file template, cột "Label fee"). */
  @Column(name = "label_fee", precision = 18, scale = 4)
  private BigDecimal labelFee;

  /** Tax xưởng theo package (file template, cột "Tax"). */
  @Column(name = "tax_cost", precision = 18, scale = 4)
  private BigDecimal taxCost;

  @Column(name = "total_amount", precision = 18, scale = 4)
  private BigDecimal totalAmount;

  @Column(name = "invoice_no", length = 128)
  private String invoiceNo;

  /**
   * Package có mặt ở CẢ sheet invoice VÀ sheet refund của file xưởng — đã trả tiền rồi được hoàn
   * lại, nên KHÔNG đối soát nữa: 5 cột chênh lệch = 0 và trạng thái {@link ReconStatus#MATCHED}
   * (xem {@code recomputePackages}). Giá trị lặp trên mọi dòng của package, giống các số theo
   * package khác.
   */
  @Builder.Default
  @Column(name = "paid_and_refunded", nullable = false)
  private boolean paidAndRefunded = false;

  /**
   * Tiền HOÀN của package theo file xưởng = tổng cột "Total amount" của các dòng ở sheet REFUND;
   * {@code null} = package không có dòng nào ở sheet refund.
   *
   * <p>Phải lưu RIÊNG chứ không suy từ {@code total_amount}: package "đã trả và refund" (có ở cả
   * hai sheet) mang số của sheet INVOICE ở {@code total_amount} — nếu không có cột này thì số hoàn
   * của nó mất hẳn, tab "Tổng hợp invoice" không có gì để trừ. Package chỉ có ở sheet refund thì
   * hai cột bằng nhau, vẫn ghi để mọi nơi đọc tiền hoàn ở cùng một chỗ.
   *
   * <p>KHÔNG tham gia đối soát (chênh lệch vẫn so {@code total_amount} với CMS). Giá trị lặp trên
   * mọi dòng của package.
   */
  @Column(name = "refund_total_amount", precision = 18, scale = 4)
  private BigDecimal refundTotalAmount;

  /** Chênh lệch base THEO PACKAGE = pkg_base_cms (CMS package) − base_cost (xưởng package). */
  @Column(name = "base_diff", precision = 18, scale = 4)
  private BigDecimal baseDiff;

  /** Chênh lệch ship THEO PACKAGE = pkg_ship_cms (CMS package) − shipping_fee (xưởng package). */
  @Column(name = "ship_diff", precision = 18, scale = 4)
  private BigDecimal shipDiff;

  /** Chênh lệch label THEO PACKAGE = pkg_label_cms − label_fee (xưởng package). */
  @Column(name = "label_diff", precision = 18, scale = 4)
  private BigDecimal labelDiff;

  /** Chênh lệch tax THEO PACKAGE = pkg_tax_cms − tax_cost (xưởng package). */
  @Column(name = "tax_diff", precision = 18, scale = 4)
  private BigDecimal taxDiff;

  /**
   * Tổng base CMS THEO PACKAGE = Σ sup_cost các item cùng package. Lặp trên mọi dòng của package.
   */
  @Column(name = "pkg_base_cms", precision = 18, scale = 4)
  private BigDecimal pkgBaseCms;

  /** Tổng ship CMS THEO PACKAGE = Σ sup_shipping_fee các item cùng package. */
  @Column(name = "pkg_ship_cms", precision = 18, scale = 4)
  private BigDecimal pkgShipCms;

  /** Tổng label CMS THEO PACKAGE = Σ sup_label_cost các item cùng package. */
  @Column(name = "pkg_label_cms", precision = 18, scale = 4)
  private BigDecimal pkgLabelCms;

  /** Tổng tax CMS THEO PACKAGE = Σ sup_tax_cost các item cùng package. */
  @Column(name = "pkg_tax_cms", precision = 18, scale = 4)
  private BigDecimal pkgTaxCms;

  /** Tổng CMS THEO PACKAGE = pkg_base_cms + pkg_ship_cms + pkg_label_cms + pkg_tax_cms. */
  @Column(name = "total_cms", precision = 18, scale = 4)
  private BigDecimal totalCms;

  /** Chênh lệch tổng THEO PACKAGE = total_cms (CMS package) − total_amount (xưởng package). */
  @Column(name = "total_diff", precision = 18, scale = 4)
  private BigDecimal totalDiff;

  /** Trạng thái đối soát suy từ 3 chênh lệch (base/ship/tổng). Lưu tiếng Anh, FE map tiếng Việt. */
  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "recon_status", nullable = false, length = 16)
  private ReconStatus reconStatus = ReconStatus.NO_INFO;

  @Column(name = "import_job_id")
  private UUID importJobId;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
