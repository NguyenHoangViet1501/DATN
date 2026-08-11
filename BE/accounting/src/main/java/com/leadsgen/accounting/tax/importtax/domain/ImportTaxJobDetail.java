package com.leadsgen.accounting.tax.importtax.domain;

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

/** 1 muc chi tiet cua job import thue (base chua co tren DB hoac dong bi bo). Append-only. */
@Entity
@Table(name = "import_tax_job_details")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ImportTaxJobDetail {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Enumerated(EnumType.STRING)
  @Column(name = "detail_type", nullable = false, length = 24)
  private TaxJobDetailType detailType;

  @Column(length = 64)
  private String shortcode;

  @Column(name = "product_name", length = 255)
  private String productName;

  @Column(name = "size_name", length = 64)
  private String sizeName;

  /**
   * Ô "Color" lấy NGUYÊN từ file — có thể là CẢ DANH SÁCH màu ("Ash,Black,Cardinal Red,…") chứ
   * không chỉ một màu, nên dài hơn hẳn {@code color_name} của variant (xem V96).
   */
  @Column(name = "color_name", length = 512)
  private String colorName;

  @Column(name = "location_id", length = 64)
  private String locationId;

  @Column(length = 64)
  private String sku;

  @Column(name = "variant_id", length = 64)
  private String variantId;

  @Column(name = "row_number_in_file")
  private Integer rowNumberInFile;

  @Column(length = 500)
  private String reason;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
