package com.leadsgen.accounting.tax.eu.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Thuế suất IOSS theo nước EU (1 dòng = 1 nước). {@code code} = mã viết tắt ISO-2 (vd "DE"), khóa
 * chính để map trực tiếp với cột COUNTRY của report sau khi chuẩn hóa. {@code rate} lưu dạng phân số
 * 4 chữ số (handbook §1.8): 0.2000 = 20%.
 */
@Entity
@Table(name = "eu_tax_rates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "code")
public class EuTaxRate {

  @Id
  @Column(length = 8)
  private String code;

  @Column(name = "country_name", nullable = false, length = 64)
  private String countryName;

  @Column(nullable = false, precision = 6, scale = 4)
  private BigDecimal rate;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
