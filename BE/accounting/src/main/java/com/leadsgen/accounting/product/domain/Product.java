package com.leadsgen.accounting.product.domain;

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

/** Master product template (nguồn hệ thống: base export — S_ID, S_SHORT_CODE, S_NAME, CATALOG). */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Product {

  /** S_ID gốc của hệ nguồn (không tự sinh); product tạo lúc import giá dùng prefix 'GEN-'. */
  @Id
  @Column(length = 64)
  private String id;

  /** S_SHORT_CODE — UNIQUE theo base export (1 shortcode = 1 product). */
  @Column(nullable = false, length = 64, unique = true)
  private String shortcode;

  @Column(nullable = false)
  private String name;

  /** CATEGORY_NAME — tên nhóm (Accessories, Decoration, ...). */
  @Column(length = 128)
  private String category;

  /** CATEGORY_ID (= S_CATALOG_ID hệ nguồn) — loose ref tới categories.id (không FK). */
  @Column(name = "category_id", length = 64)
  private String categoryId;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
