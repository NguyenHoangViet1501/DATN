package com.leadsgen.accounting.tax.importtax.domain;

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
 * Thue nhap khau US/WW/EU theo variant (tinh theo quantity hoac package).
 */
@Entity
@Table(name = "variant_import_taxes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class VariantImportTax {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Builder.Default
  @Column(name = "calc_type", nullable = false, length = 32)
  private String calcType = "quantity";

  /** Job import da tao/cap nhat ban ghi nay (de thu hoi theo batch). NULL = du lieu cu. */
  @Column(name = "batch_id")
  private UUID batchId;

  @Column(name = "tax_us", precision = 12, scale = 2)
  private BigDecimal taxUs;

  @Column(name = "tax_eu", precision = 12, scale = 2)
  private BigDecimal taxEu;

  @Column(name = "tax_ww", precision = 12, scale = 2)
  private BigDecimal taxWw;

  /** Co xoa mem: false = hoat dong, true = da xoa. */
  @Builder.Default
  @Column(nullable = false)
  private boolean deleted = false;

  @Version
  private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  private Instant updatedAt;
}
