package com.leadsgen.accounting.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 1 mục chi tiết của job "Update sản phẩm" — lịch sử từng thay đổi (tạo/xoá variant, đổi sku, đổi
 * location...) kèm giá trị cũ→mới để xem lại "đã update cái gì và như nào". Append-only.
 */
@Entity
@Table(name = "product_update_job_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ProductUpdateJobDetail {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private ProductUpdateAction action;

  @Column(name = "row_number_in_file")
  private Integer rowNumberInFile;

  @Column(length = 64)
  private String shortcode;

  @Column(length = 64)
  private String sku;

  @Column(name = "variant_id", length = 64)
  private String variantId;

  @Column(name = "location_id", length = 64)
  private String locationId;

  /** Tên trường thay đổi (sku / name / info / tag) cho action *_UPDATED. */
  @Column(length = 32)
  private String field;

  @Column(name = "old_value", length = 255)
  private String oldValue;

  @Column(name = "new_value", length = 255)
  private String newValue;

  @Column(length = 500)
  private String note;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
