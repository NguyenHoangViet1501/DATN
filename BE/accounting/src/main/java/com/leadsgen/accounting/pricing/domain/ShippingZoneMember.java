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
 * Thành viên zone ship theo TỪNG file giá (scope = tag, vd "Matterhorn"). Parse từ header lúc
 * import: mỗi mã (state/country) → zone_key. 1 tag dùng chung cho mọi location cùng tag (không nhân
 * bản). US (đất liền) và WW (catch-all) KHÔNG lưu — resolver fallback. Loose coupling: tag không
 * FK.
 */
@Entity
@Table(name = "shipping_zone_members")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ShippingZoneMember {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** tag file giá (= locations.tag, vd "Matterhorn") — scope zone, loose ref không FK. */
  @Column(nullable = false, length = 64)
  private String tag;

  /** Mã state (vd AK) hoặc country (vd NL) — UNIQUE trong (tag, price_source). */
  @Column(name = "member_code", nullable = false, length = 8)
  private String memberCode;

  /** Nguồn giá sở hữu bộ zone này — FACTORY (giá xưởng) hay PROMOTION (CTKM) tách riêng. */
  @Builder.Default
  @Enumerated(EnumType.STRING)
  @Column(name = "price_source", nullable = false, length = 16)
  private PriceSource priceSource = PriceSource.FACTORY;

  /**
   * Zone key trỏ tới variant_shipping_prices.zone (US_STATE hoặc C_&lt;codes&gt;). Dài 255 vì key
   * nhóm country nối mọi mã ISO-2 của nhóm: bảng giá Champy gộp 31 nước EU thành 1 cột → 94 ký tự.
   */
  @Column(name = "zone_key", nullable = false, length = 255)
  private String zoneKey;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private ZoneKind kind;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
