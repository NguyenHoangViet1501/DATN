package com.leadsgen.accounting.costreport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

  @Column(name = "sup_cost", precision = 18, scale = 4)
  private BigDecimal supCost;

  @Column(name = "sup_shipping_fee", precision = 18, scale = 4)
  private BigDecimal supShippingFee;

  // ----- Dữ liệu XƯỞNG (file template) — bổ sung sau, khớp theo PackageID -----

  @Column(name = "partner", length = 128)
  private String partner;

  @Column(name = "base_cost", precision = 18, scale = 4)
  private BigDecimal baseCost;

  @Column(name = "shipping_fee", precision = 18, scale = 4)
  private BigDecimal shippingFee;

  @Column(name = "total_amount", precision = 18, scale = 4)
  private BigDecimal totalAmount;

  @Column(name = "invoice_no", length = 128)
  private String invoiceNo;

  /** Chênh lệch base = sup_cost (CMS) − base_cost (xưởng). */
  @Column(name = "base_diff", precision = 18, scale = 4)
  private BigDecimal baseDiff;

  /** Chênh lệch ship = sup_shipping_fee (CMS) − shipping_fee (xưởng). */
  @Column(name = "ship_diff", precision = 18, scale = 4)
  private BigDecimal shipDiff;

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
