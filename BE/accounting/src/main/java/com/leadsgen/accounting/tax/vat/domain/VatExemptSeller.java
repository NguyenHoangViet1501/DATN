package com.leadsgen.accounting.tax.vat.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Seller được miễn thuế VAT (trước đây đồng bộ từ Oracle, nay thêm tay; chỉ state = 'approved'
 * có hiệu lực). Bảng độc lập, không khóa ngoại. {@code id} giữ nguyên S_ID gốc làm khóa chính.
 */
@Entity
@Table(name = "vat_exempt_sellers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class VatExemptSeller {

  @Id
  @Column(name = "s_id", length = 64)
  private String id;

  @Column(name = "user_id", nullable = false, length = 32)
  private String userId;

  @Column(name = "vat_number", length = 32)
  private String vatNumber;

  @Column(name = "country_code", length = 2)
  private String countryCode;

  @Column(length = 255)
  private String company;

  @Builder.Default
  @Column(nullable = false)
  private boolean valid = true;

  @Column(nullable = false, length = 32)
  private String state;

  @Column(name = "source_created")
  private LocalDate sourceCreated;

  @Column(name = "source_updated")
  private LocalDate sourceUpdated;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
