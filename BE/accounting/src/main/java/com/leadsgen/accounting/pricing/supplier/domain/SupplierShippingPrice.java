package com.leadsgen.accounting.pricing.supplier.domain;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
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
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Giá ship trả sup: method × zone × (1st/adding) — cấu trúc y như giá ship bên bán. TSC không có
 * cột ship; xưởng khác có. Zone key động theo file (US / US_STATE / WW / C_&lt;codes&gt;);
 * membership của zone lưu ở {@code shipping_zone_members} với price_source = SUPPLIER.
 */
@Entity
@Table(name = "supplier_shipping_prices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class SupplierShippingPrice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private ShippingMethod method;

  /** Zone key: US / US_STATE / WW / C_&lt;codes&gt; — xem {@code ShippingZoneMember#zoneKey}. */
  @Column(nullable = false, length = 255)
  private String zone;

  @Column(name = "first_amount", precision = 12, scale = 2)
  private BigDecimal firstAmount;

  @Column(name = "adding_amount", precision = 12, scale = 2)
  private BigDecimal addingAmount;

  /** Khoá window (= supplier_price_sheets.apply_from của cùng lần import). */
  @Column(name = "apply_from", nullable = false)
  private LocalDateTime applyFrom;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "batch_id")
  private UUID batchId;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
