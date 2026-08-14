package com.leadsgen.accounting.tax.importtax.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** Job import thue nhap khau — luu trang thai + ket qua 1 lan import file de xem lich su/thu hoi. */
@Entity
@Table(name = "import_tax_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ImportTaxJob {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "source_file", length = 255)
  private String sourceFile;

  /** Loai tinh thue cua lan import (quantity|package). */
  @Column(name = "calc_type", nullable = false, length = 32)
  private String calcType;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private ImportTaxJobStatus status;

  @Builder.Default
  @Column(name = "rows_total", nullable = false)
  private int rowsTotal = 0;

  @Builder.Default
  @Column(name = "variants_priced", nullable = false)
  private int variantsPriced = 0;

  @Builder.Default
  @Column(name = "variants_created", nullable = false)
  private int variantsCreated = 0;

  @Builder.Default
  @Column(name = "products_not_found", nullable = false)
  private int productsNotFound = 0;

  @Builder.Default
  @Column(name = "rows_skipped", nullable = false)
  private int rowsSkipped = 0;

  @Column(name = "error_message", length = 1000)
  private String errorMessage;

  @Column(name = "skipped_reasons", length = 4000)
  private String skippedReasons;

  /** Cua so hieu luc cua lan import nay (hien o lich su): moc bat dau. */
  @Column(name = "apply_from")
  private java.time.LocalDateTime applyFrom;

  /** Moc ket thuc; NULL = vo thoi han (hoac job cu chua co khai niem cua so). */
  @Column(name = "apply_to")
  private java.time.LocalDateTime applyTo;

  /** Moc thu hoi: da soft-delete toan bo thue cua batch nay. NULL = chua thu hoi. */
  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Version private Long version;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;

  @Column(name = "started_at")
  private Instant startedAt;

  @Column(name = "finished_at")
  private Instant finishedAt;

  @UpdateTimestamp private Instant updatedAt;
}
