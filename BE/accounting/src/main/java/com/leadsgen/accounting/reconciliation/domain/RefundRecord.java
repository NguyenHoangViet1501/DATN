package com.leadsgen.accounting.reconciliation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 1 dòng refund import (theo job đối soát) — chỉ giữ dòng Refund Type = refund. Cộng vào báo cáo
 * nhóm xưởng: Refund quantity (Σ quantity) + Amount refund (Σ amount) theo partner → sup. Re-import
 * job = xoá hết dòng cũ của job rồi ghi lại (idempotent).
 */
@Entity
@Table(name = "refund_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class RefundRecord {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Column(name = "order_id", length = 64)
  private String orderId;

  @Column(name = "partner_name", length = 255)
  private String partnerName;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal quantity;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Column(name = "refund_date")
  private LocalDate refundDate;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
