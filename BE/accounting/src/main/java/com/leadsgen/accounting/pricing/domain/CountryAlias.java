package com.leadsgen.accounting.pricing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Map tên nước (cột COUNTRY trong sale report — tên tiếng Anh đầy đủ vd "United Kingdom") → mã ISO-2
 * (vd "GB"). Cầu nối để resolve zone ship: report dùng tên đầy đủ còn {@code shipping_zone_members}
 * dùng mã 2 ký tự. Chỉ seed các nước có zone ship riêng; nước khác để resolver fallback WW.
 * {@code countryName} lưu UPPERCASE để tra không phân biệt hoa thường.
 */
@Entity
@Table(name = "country_aliases")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CountryAlias {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** Tên nước UPPERCASE (vd "UNITED KINGDOM") — khớp cột COUNTRY trong sale report. */
  @Column(name = "country_name", nullable = false, length = 128)
  private String countryName;

  /** Mã ISO-2 (vd "GB") — khớp shipping_zone_members.member_code. */
  @Column(nullable = false, length = 2)
  private String iso2;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
