package com.leadsgen.accounting.reconciliation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Package CŨ của 1 đơn REMAKE (Old FF ID) cần LOẠI khỏi đối soát của 1 job. Import từ file "Order
 * Remake List" (Order ID + Old FF ID). Cộng dồn theo (job, order, package).
 */
@Entity
@Table(name = "remade_packages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class RemadePackage {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", nullable = false)
  private UUID jobId;

  @Column(name = "order_id", nullable = false, length = 64)
  private String orderId;

  /** Old FF ID = package cũ bị remake → loại khỏi đối soát. */
  @Column(name = "package_id", nullable = false, length = 64)
  private String packageId;

  @CreationTimestamp
  @Column(updatable = false)
  private Instant createdAt;
}
