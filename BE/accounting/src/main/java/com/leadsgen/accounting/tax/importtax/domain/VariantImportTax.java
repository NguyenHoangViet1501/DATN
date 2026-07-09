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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Thue nhap khau US/WW theo variant.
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

  @Column(name = "variant_id", nullable = false, length = 64, unique = true)
  private String variantId;

  @Column(name = "tax_us", precision = 12, scale = 2)
  private BigDecimal taxUs;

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
