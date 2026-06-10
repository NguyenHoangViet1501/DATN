package com.leadsgen.accounting.pricing.domain;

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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Phí in mặt 2 (Second side price) — long format vì tập cột đổi theo nhà cung cấp. {@code feeType}
 * chuẩn hoá từ tên cột. UNIQUE(variant_id, fee_type).
 */
@Entity
@Table(name = "variant_side_fees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class VariantSideFee {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Column(name = "fee_type", nullable = false, length = 64)
  private String feeType;

  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", nullable = false, length = 16)
  private PriceSource priceSource = PriceSource.FACTORY;

  @Column(precision = 12, scale = 2)
  private BigDecimal amount;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
