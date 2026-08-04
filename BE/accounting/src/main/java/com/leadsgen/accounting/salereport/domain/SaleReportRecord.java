package com.leadsgen.accounting.salereport.domain;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * 1 line-item của Sale report (nạp từ CSV). Khóa nghiệp vụ UNIQUE(order_id, package_id,
 * shipping_seq, sku). Doanh thu tính theo {@code paymentDate}. {@code seller_paid/system_*} là giá
 * trị hệ thống để đối soát; {@code sellerTier}/{@code zone} là snapshot điền ở bước đối soát (giai
 * đoạn ingest = null).
 */
@Entity
@Table(name = "sale_report_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaleReportRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // ----- khóa line-item -----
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

  // ----- định danh / SKU -----
  @Column(name = "ff_sku", length = 64)
  private String ffSku;

  @Column(name = "product_name", length = 512)
  private String productName;

  @Column(name = "order_ref", length = 255)
  private String orderRef;

  @Column(name = "order_type", length = 32)
  private String orderType;

  @Column(length = 32)
  private String status;

  // ----- dimension đối soát -----
  @Column(name = "seller_id", length = 64)
  private String sellerId;

  @Column(name = "seller_email", length = 255)
  private String sellerEmail;

  @Column(name = "partner_name", length = 128)
  private String partnerName;

  @Column(name = "location_id", length = 64)
  private String locationId;

  @Column(name = "shipping_method", length = 32)
  private String shippingMethod;

  @Column(name = "shipping_group", length = 64)
  private String shippingGroup;

  @Column(length = 64)
  private String country;

  @Column(name = "add_state", length = 64)
  private String addState;

  @Column(name = "zip_code", length = 32)
  private String zipCode;

  @Column private Integer qty;

  @Column(name = "plf_version", length = 16)
  private String plfVersion;

  // ----- JSON động -----
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private String side;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "json")
  private String addons;

  @Column(name = "production_method", length = 32)
  private String productionMethod;

  // ----- giá trị hệ thống (đối soát B2) -----
  @Column(name = "seller_paid", precision = 18, scale = 4)
  private BigDecimal sellerPaid;

  @Column(name = "system_base_cost", precision = 18, scale = 4)
  private BigDecimal systemBaseCost;

  @Column(name = "system_shipping_fee", precision = 18, scale = 4)
  private BigDecimal systemShippingFee;

  @Column(name = "system_tax", precision = 18, scale = 4)
  private BigDecimal systemTax;

  @Column(name = "buyer_paid", precision = 18, scale = 4)
  private BigDecimal buyerPaid;

  /** Giảm giá theo dòng (cột DISCOUNT). Tổng discount của order trừ vào buyer paid tính. */
  @Column(name = "discount", precision = 18, scale = 4)
  private BigDecimal discount;

  // ----- ngày -----
  @Column(name = "payment_date")
  private LocalDateTime paymentDate;

  @Column(name = "order_date")
  private LocalDateTime orderDate;

  @Column(name = "accepted_date")
  private LocalDateTime acceptedDate;

  @Column(name = "shipped_date")
  private LocalDateTime shippedDate;

  @Column(name = "refund_amount", precision = 18, scale = 4)
  private BigDecimal refundAmount;

  @Column(name = "refund_date")
  private LocalDateTime refundDate;

  // ----- trace thanh toán (B3) -----
  @Column(name = "payment_method", length = 32)
  private String paymentMethod;

  @Column(name = "transaction_id", length = 128)
  private String transactionId;

  @Column(name = "tracking_code", length = 64)
  private String trackingCode;

  @Column(name = "ioss", length = 64)
  private String ioss;

  // ----- snapshot (điền ở bước đối soát) -----
  @Column(name = "seller_tier")
  private Integer sellerTier;

  @Column(length = 64)
  private String zone;

  // ----- audit -----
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
