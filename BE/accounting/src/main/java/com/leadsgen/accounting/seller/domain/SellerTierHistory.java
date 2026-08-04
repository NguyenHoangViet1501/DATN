package com.leadsgen.accounting.seller.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Tier (bậc) của 1 seller trong 1 kỳ hiệu lực — nguồn file {@code tier_user.csv}. Một seller có thể
 * có nhiều kỳ tier; khóa nghiệp vụ UNIQUE(seller_id, effective_from). {@code tier} lưu NGUYÊN BẢN
 * 0–6 (0–5 = Starter→Diamond; tier 6 sẽ có giá riêng, import sau). API Sale report không trả tier:
 * report mang {@code seller_id}, tool tra bảng này để chọn giá base đúng theo tier.
 */
@Entity
@Table(name = "seller_tier_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SellerTierHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** S_USER_ID (vd "A36124"). */
  @Column(name = "seller_id", nullable = false, length = 64)
  private String sellerId;

  /** S_NAME (có thể null). */
  @Column(name = "seller_name")
  private String sellerName;

  /** S_EMAIL. */
  @Column(name = "seller_email")
  private String sellerEmail;

  /** N_TIER nguyên bản 0–6. */
  @Column(nullable = false)
  private Integer tier;

  /** D_CREATE — tier có hiệu lực từ (ngày nghiệp vụ, không timezone). */
  @Column(name = "effective_from")
  private LocalDateTime effectiveFrom;

  /** D_EXPIRE — tier hết hiệu lực. */
  @Column(name = "effective_to")
  private LocalDateTime effectiveTo;

  /** Xoá mềm kỳ tier (import tay sai): true → ẩn khỏi danh sách + đối soát. Import lại đúng hồi sinh. */
  @Builder.Default
  @Column(nullable = false)
  private boolean deleted = false;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
