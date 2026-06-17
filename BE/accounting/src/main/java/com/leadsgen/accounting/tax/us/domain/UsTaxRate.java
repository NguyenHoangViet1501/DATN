package com.leadsgen.accounting.tax.us.domain;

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
 * Thuế suất bán hàng theo bang US (1 dòng = 1 bang). {@code code} = mã bang (vd "TX"), khóa chính.
 * {@code rate} lưu dạng phân số 4 chữ số (handbook §1.8): 0.0875 = 8.75%. Module tách riêng EU để
 * sửa độc lập; report hiện chưa có tax US nên đợt này chỉ hiển thị bảng tham chiếu.
 */
@Entity
@Table(name = "us_tax_rates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "code")
public class UsTaxRate {

  @Id
  @Column(length = 8)
  private String code;

  @Column(name = "state_name", nullable = false, length = 64)
  private String stateName;

  @Column(nullable = false, precision = 6, scale = 4)
  private BigDecimal rate;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
