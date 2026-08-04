package com.leadsgen.accounting.costreport.domain;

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

/**
 * Ghi chú kế toán nhập tay cho 1 PACKAGE trong đối soát giá vốn của 1 job. cost_records là line-item
 * (nhiều dòng/package) và bị upsert khi bổ sung report, nên note gắn theo bộ (job_id, order_id,
 * package_id) — trùng cấp hiển thị theo package của bảng FE.
 */
@Entity
@Table(name = "cost_record_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CostRecordNote {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  @Builder.Default
  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId = "";

  @Column(name = "note", length = 2000)
  private String note;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @CreationTimestamp
  @Column(name = "created_at", updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at")
  private Instant updatedAt;
}
