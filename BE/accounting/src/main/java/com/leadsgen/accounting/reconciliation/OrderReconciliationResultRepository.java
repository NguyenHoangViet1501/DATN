package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi snapshot kết quả đối soát theo order. */
public interface OrderReconciliationResultRepository
    extends JpaRepository<OrderReconciliationResult, Long> {

  /**
   * Trang kết quả của 1 job, sắp theo order_id (khớp thứ tự /records để FE merge theo trang). Lọc
   * theo partner_name khi {@code partner} != null (null = mọi partner).
   */
  @Query(
      "select r from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:status is null or r.status = :status) order by r.orderId asc")
  Page<OrderReconciliationResult> findByJobIdAndPartner(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      Pageable pageable);

  /**
   * Toàn bộ kết quả của 1 job để xuất CSV (không phân trang — bị chặn theo job). Lọc theo
   * partner_name khi {@code partner} != null; {@code mismatchOnly} = true thì chỉ lấy đơn chưa khớp
   * (status &lt;&gt; MATCHED, gồm cả MISMATCH lẫn MISSING_PRICE). Sắp theo order_id.
   */
  @Query(
      "select r from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:mismatchOnly = false or r.status <> 'MATCHED') order by r.orderId asc")
  List<OrderReconciliationResult> findForExport(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("mismatchOnly") boolean mismatchOnly);

  /** Toan bo ket qua order-level cua job de apply payment_history sau khi da tinh snapshot. */
  List<OrderReconciliationResult> findByJobId(UUID jobId);

  /** Xoá snapshot cũ của job trước khi ghi lại (idempotent khi tính lại). */
  @Transactional
  void deleteByJobId(UUID jobId);

  @Query(
      "select sum(case when r.buyerPaidActual is not null then r.buyerPaidSelf else 0 end) as buyerPaidSelfTotal,"
          + " sum(r.buyerPaidActual) as buyerPaidActualTotal,"
          + " sum(r.diff) as diffTotal"
          + " from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:status is null or r.status = :status)")
  ReconciliationSummaryProjection sumReconciliationResults(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId);

  interface ReconciliationSummaryProjection {
    BigDecimal getBuyerPaidSelfTotal();

    BigDecimal getBuyerPaidActualTotal();

    BigDecimal getDiffTotal();
  }

  @Query(
      "select r.sellerId as sellerId, "
          + " coalesce(max(rec.sellerEmail), '') as sellerEmail, "
          + " sum(case when r.buyerPaidActual is not null then r.buyerPaidSelf else 0 end) as buyerPaidSelf, "
          + " sum(case when r.buyerPaidActual is not null then r.sellerPaidSystem else 0 end) as sellerPaidSystem, "
          + " sum(r.buyerPaidActual) as buyerPaidActual "
          + " from OrderReconciliationResult r "
          + " left join SaleReportRecord rec on r.jobId = rec.importJobId and r.orderId = rec.orderId "
          + " where r.jobId = :jobId "
          + " group by r.sellerId "
          + " order by r.sellerId asc")
  List<SellerSummaryProjection> findSellerSummaries(@Param("jobId") UUID jobId);

  interface SellerSummaryProjection {
    String getSellerId();

    String getSellerEmail();

    BigDecimal getBuyerPaidSelf();

    BigDecimal getSellerPaidSystem();

    BigDecimal getBuyerPaidActual();
  }
}
