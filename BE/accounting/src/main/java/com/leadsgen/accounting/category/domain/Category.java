package com.leadsgen.accounting.category.domain;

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

/** Master category sản phẩm (nguồn hệ thống: CATEGORY_ID, CATEGORY_NAME). */
@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Category {

  /** Giữ nguyên CATEGORY_ID gốc của hệ nguồn (= S_CATALOG_ID); không tự sinh. */
  @Id
  @Column(length = 64)
  private String id;

  @Column(nullable = false, length = 128, unique = true)
  private String name;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
