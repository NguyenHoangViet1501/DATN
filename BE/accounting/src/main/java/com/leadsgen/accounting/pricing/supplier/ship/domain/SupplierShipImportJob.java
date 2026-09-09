package com.leadsgen.accounting.pricing.supplier.ship.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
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
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 1 lần import giá ship trả sup theo bậc cân. {@code id} chính là {@code batch_id} gắn trên các
 * dòng giá → thu hồi = tắt active theo batch.
 *
 * <p>Không có cột trạng thái: import chạy đồng bộ trong một transaction nên file lỗi là rollback,
 * mọi job lưu được đều đã thành công.
 */
@Entity
@Table(name = "supplier_ship_import_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SupplierShipImportJob {

  @Id private UUID id;

  @Column(name = "workshop_key", nullable = false, length = 64)
  private String workshopKey;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  @Column(name = "apply_from", nullable = false)
  private LocalDateTime applyFrom;

  @Column(name = "apply_to")
  private LocalDateTime applyTo;

  /** Số dòng nước × nhóm sản phẩm đọc được từ file. */
  @Builder.Default
  @Column(name = "country_rows", nullable = false)
  private int countryRows = 0;

  /** Số BẬC giá đã ghi (mỗi bậc là 1 dòng trong supplier_ship_weight_prices). */
  @Builder.Default
  @Column(name = "price_rows", nullable = false)
  private int priceRows = 0;

  /** Số bản cũ CÙNG ĐỢT bị tắt khi re-import (0 = đợt mới). */
  @Builder.Default
  @Column(name = "replaced_rows", nullable = false)
  private int replacedRows = 0;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
