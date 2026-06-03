package com.leadsgen.accounting.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Master product template theo shortcode (nguồn hệ thống: S_SHORT_CODE, S_NAME_1). */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Product {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  /**
   * S_SHORT_CODE — KHÔNG unique (cùng shortcode có thể nhiều dòng); phân biệt thật ở sku theo
   * location.
   */
  @Column(nullable = false, length = 64)
  private String shortcode;

  @Column(nullable = false)
  private String name;

  @Column(length = 128)
  private String category;

  @Builder.Default
  @Column(nullable = false)
  private boolean active = true;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @UpdateTimestamp private Instant updatedAt;
}
