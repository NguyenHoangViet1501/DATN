package com.leadsgen.accounting.pricing.supplier.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Header bảng giá TRẢ SUP của 1 variant trong 1 cửa sổ hiệu lực: mã sup base, weight và Blank Price
 * (giá trả sup chỉ có 1 mức, không chia bậc tier như giá bán). Loose ref tới product_variants.id /
 * locations.id (không FK). Nhiều window cùng active/variant — khoá theo {@code apply_from}.
 */
@Entity
@Table(name = "supplier_price_sheets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class SupplierPriceSheet {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "variant_id", nullable = false, length = 64)
  private String variantId;

  @Column(name = "location_id", length = 64)
  private String locationId;

  @Column(name = "product_shortcode", nullable = false, length = 64)
  private String productShortcode;

  /** Cột "Mã Sup base" trong file — mã base phía xưởng ("Na"/rỗng → null). */
  @Column(name = "sup_base_code", length = 64)
  private String supBaseCode;

  @Column(name = "weight_oz", precision = 10, scale = 3)
  private BigDecimal weightOz;

  @Column(name = "weight_gram", precision = 10, scale = 2)
  private BigDecimal weightGram;

  @Column(name = "blank_price", precision = 12, scale = 2)
  private BigDecimal blankPrice;

  /** START cửa sổ hiệu lực (khoá window, bắt buộc) — nhập ở form upload. */
  @Column(name = "apply_from", nullable = false)
  private LocalDateTime applyFrom;

  /** END (tuỳ chọn); NULL = từ apply_from trở đi, không hạn cuối. */
  @Column(name = "apply_to")
  private LocalDateTime applyTo;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** Bản đang hiệu lực? Import lại cùng window / thu hồi job → false (giữ lịch sử). */
  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  /** Batch import (= supplier_price_import_jobs.id) tạo bản này. */
  @Column(name = "batch_id")
  private UUID batchId;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
