package com.leadsgen.accounting.pricing.supplier.ship.domain;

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
 * Một BẬC CÂN của giá ship trả sup: xưởng × nước nhận × nhóm sản phẩm × trần cân → giá.
 *
 * <p>Khác {@code SupplierShippingPrice} (giá ship theo variant × method × zone): ở đây giá KHÔNG
 * phụ thuộc variant mà phụ thuộc CÂN CỦA CẢ KIỆN, nên khoá không có variant_id. {@code
 * weight_g_max} là TRẦN của bậc theo gram: 249 nghĩa là kiện ≤ 249g.
 *
 * <p>Bậc bị BỎ TRỐNG trong file = xưởng không nhận cân đó → KHÔNG lưu dòng (khác với lưu 0). Tầng
 * tính sau này thiếu bậc thì phải đánh dấu thiếu giá.
 */
@Entity
@Table(name = "supplier_ship_weight_prices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
@SQLRestriction("active = 1")
public class SupplierShipWeightPrice {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** Tag/tên xưởng, chọn ở form import — file giá ship không có cột Location. */
  @Column(name = "workshop_key", nullable = false, length = 64)
  private String workshopKey;

  /** ISO2 nước nhận; {@code WW} cho phần còn lại nếu file khai. */
  @Column(name = "dest_country", nullable = false, length = 8)
  private String destCountry;

  /** Tên nước ghi trong file ("United Kingdom", "Great Britain") — chỉ để hiển thị. */
  @Column(name = "country_label", length = 128)
  private String countryLabel;

  /**
   * Nhóm sản phẩm chuẩn hoá từ cột Product: {@code ALL}, {@code POSTER}, {@code OTHER_PRODUCTS}.
   */
  @Column(name = "product_group", nullable = false, length = 64)
  private String productGroup;

  @Column(name = "product_label", length = 64)
  private String productLabel;

  /** Trần cân của bậc theo GRAM. */
  @Column(name = "weight_g_max", nullable = false)
  private Integer weightGMax;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  /** Khoá đợt giá (nhập ở form import) — mọi dòng của một lần import chung mốc này. */
  @Column(name = "apply_from", nullable = false)
  private LocalDateTime applyFrom;

  @Column(name = "apply_to")
  private LocalDateTime applyTo;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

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
