package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi snapshot đối soát theo từng dòng line-item. */
public interface OrderReconciliationLineResultRepository
    extends JpaRepository<OrderReconciliationLineResult, Long> {

  /** Dòng đối soát của các order trong 1 job (sắp ổn định để FE ghép theo line key). */
  List<OrderReconciliationLineResult>
      findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
          UUID jobId, Collection<String> orderIds);

  /**
   * Tổng Lệch T6−T0 của TOÀN bộ order khớp bộ lọc (partner/status/orderId) — grand total cho cả
   * report, không theo trang. tier_diff_t6_t0 ở cấp dòng nên lọc qua order khớp (subquery).
   */
  @Query(
      "select coalesce(sum(l.tierDiffT6T0), 0) from OrderReconciliationLineResult l"
          + " where l.jobId = :jobId and l.orderId in ("
          + " select r.orderId from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:status is null or r.status = :status))")
  BigDecimal sumTierDiffT6T0(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId);

  /** Xoá snapshot dòng cũ của job trước khi ghi lại (idempotent). */
  @Transactional
  void deleteByJobId(UUID jobId);
}
