package com.leadsgen.accounting.location.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** Master location/supplier (nguồn hệ thống: S_ID, S_NAME, S_INFO, S_TAG). */
@Entity
@Table(name = "locations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Location {

  /** Giữ nguyên S_ID gốc của hệ thống nguồn (không tự sinh) để map trực tiếp với product. */
  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false)
  private String name;

  private String info;

  private String tag;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  /** Xưởng thuộc khu vực EU (dùng cho tính tax VAT EU/UK). Đặt theo tag ở màn Quản lý xưởng. */
  @Builder.Default
  @Column(nullable = false)
  private boolean eu = false;

  /** Xưởng thuộc khu vực US. Đặt theo tag ở màn Quản lý xưởng. */
  @Builder.Default
  @Column(nullable = false)
  private boolean us = false;

  /**
   * Xưởng thuộc khu vực UK (dùng cho rule VAT UK: xưởng UK + ship đến UK). Loại trừ với eu/us — đặt
   * theo tag ở màn Quản lý xưởng.
   */
  @Builder.Default
  @Column(nullable = false)
  private boolean uk = false;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
