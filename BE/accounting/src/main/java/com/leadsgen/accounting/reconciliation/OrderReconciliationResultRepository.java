package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:status is null or r.status = :status) order by r.orderId asc")
  Page<OrderReconciliationResult> findByJobIdAndPartner(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);

  /**
   * Toàn bộ kết quả của 1 job để xuất CSV (không phân trang — bị chặn theo job). Lọc theo
   * partner_name khi {@code partner} != null; {@code mismatchOnly} = true thì chỉ lấy đơn chưa khớp
   * (status &lt;&gt; MATCHED, gồm cả MISMATCH lẫn MISSING_PRICE). Sắp theo order_id.
   */
  @Query(
      "select r from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:mismatchOnly = false or r.status <> 'MATCHED')"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to) order by r.orderId asc")
  List<OrderReconciliationResult> findForExport(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("mismatchOnly") boolean mismatchOnly,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to);

  /** Toan bo ket qua order-level cua job de apply payment_history sau khi da tinh snapshot. */
  List<OrderReconciliationResult> findByJobId(UUID jobId);

  /**
   * Snapshot của một tập order trong 1 job — dùng để bù "Buyer Paid thực tế" (đã áp payment_history)
   * vào bản what-if xem chênh lệch giá theo tier (số thực tế độc lập với tier).
   */
  List<OrderReconciliationResult> findByJobIdAndOrderIdIn(UUID jobId, Collection<String> orderIds);

  /**
   * Xoá kết quả của MỘT SỐ order trong job (bulk DML, chạy ngay) — thu hồi 1 đợt lịch sử xoá trạng
   * thái hiện tại của các đơn rồi ghi lại bản trước đợt; phải xoá trước khi INSERT để không đụng khoá
   * trùng uk_order_recon_job_order.
   */
  @Modifying
  @Transactional
  @Query("delete from OrderReconciliationResult r where r.jobId = :jobId and r.orderId in :orderIds")
  void deleteByJobIdAndOrderIdIn(
      @Param("jobId") UUID jobId, @Param("orderIds") Collection<String> orderIds);

  /**
   * Các mốc payment_date (distinct, còn kèm giờ) của job — service quy về NGÀY để refund chỉ tính
   * theo đúng tập ngày report thực có (tránh cộng dư refund ngày report không có đơn).
   */
  @Query(
      "select distinct r.paymentDate from OrderReconciliationResult r"
          + " where r.jobId = :jobId and r.paymentDate is not null")
  List<LocalDateTime> findDistinctPaymentDates(@Param("jobId") UUID jobId);

  /**
   * Xoá snapshot cũ của job trước khi ghi lại (idempotent khi tính lại). Bulk DML (chạy ngay) thay vì
   * derived delete — derived delete xếp hàng trong persistence context và Hibernate flush INSERT
   * TRƯỚC DELETE → đụng khoá trùng uk_order_recon_job_order khi tính lại trên job đã có snapshot.
   */
  @Modifying
  @Transactional
  @Query("delete from OrderReconciliationResult r where r.jobId = :jobId")
  void deleteByJobId(@Param("jobId") UUID jobId);

  @Query(
      "select sum(case when r.buyerPaidActual is not null then r.buyerPaidSelf else 0 end) as buyerPaidSelfTotal,"
          + " sum(r.buyerPaidActual) as buyerPaidActualTotal,"
          + " sum(r.diff) as diffTotal,"
          + " sum(case when r.buyerPaidActual is not null then coalesce(r.tierDiffT6T0, 0) else 0 end) as tierDiffWithPaymentTotal,"
          + " sum(r.sellerPaidSystem) as sellerPaidSystemTotal"
          + " from OrderReconciliationResult r where r.jobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:status is null or r.status = :status)")
  ReconciliationSummaryProjection sumReconciliationResults(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to);

  /**
   * Đếm số ĐƠN theo trạng thái đối soát cho tập job — 1 query cho cả trang lịch sử (tránh N+1). Mỗi
   * phần tử: [job_id (UUID), status (String), count].
   */
  @Query(
      "select r.jobId, r.status, count(r) from OrderReconciliationResult r"
          + " where r.jobId in :jobIds group by r.jobId, r.status")
  List<Object[]> countByStatus(@Param("jobIds") Collection<UUID> jobIds);

  interface ReconciliationSummaryProjection {
    BigDecimal getBuyerPaidSelfTotal();

    BigDecimal getBuyerPaidActualTotal();

    BigDecimal getDiffTotal();

    /**
     * Tổng cashback tier6 (Lệch T6→T0) của các đơn ĐÃ có payment — trừ khỏi tổng lệch toàn report
     * để đơn tier6 khớp (chênh tier0 đúng bằng cashback) không bị tính vào chênh lệch.
     */
    BigDecimal getTierDiffWithPaymentTotal();

    BigDecimal getSellerPaidSystemTotal();
  }

  /**
   * Báo cáo tổng hợp theo seller. Lọc theo payment_date khi {@code from}/{@code to} != null (đơn
   * không có payment_date bị loại khi có áp khoảng vì không thoả điều kiện so sánh). {@code to} là
   * mốc loại trừ (thường truyền đầu ngày kế tiếp).
   */
  @Query(
      "select r.sellerId as sellerId, "
          + " sum(r.buyerPaidSelf) as buyerPaidSelf, "
          + " sum(coalesce(r.sellerPaidSystem, 0) + coalesce(r.scanSelf, 0)) as sellerPaidSystem, "
          + " sum(r.buyerPaidActual) as buyerPaidActual "
          + " from OrderReconciliationResult r "
          + " where r.jobId = :jobId and r.buyerPaidActual is not null "
          + " and (:from is null or r.paymentDate >= :from) "
          + " and (:to is null or r.paymentDate < :to) "
          + " group by r.sellerId "
          + " order by r.sellerId asc")
  List<SellerSummaryProjection> findSellerSummaries(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  /**
   * Tổng "tự tính" (buyer_paid_self) theo TỪNG NGÀY của mỗi seller (cùng bộ lọc như {@link
   * #findSellerSummaries}: chỉ đơn có payment). Dùng dựng các cột giá theo ngày ở báo cáo Seller.
   */
  @Query(
      "select r.sellerId as sellerId, cast(r.paymentDate as date) as day, "
          + " sum(r.buyerPaidSelf) as amount "
          + " from OrderReconciliationResult r "
          + " where r.jobId = :jobId and r.buyerPaidActual is not null and r.paymentDate is not null "
          + " and (:from is null or r.paymentDate >= :from) "
          + " and (:to is null or r.paymentDate < :to) "
          + " group by r.sellerId, cast(r.paymentDate as date)")
  List<SellerDailyProjection> findSellerDailySelf(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  interface SellerDailyProjection {
    String getSellerId();

    java.time.LocalDate getDay();

    BigDecimal getAmount();
  }

  interface SellerSummaryProjection {
    String getSellerId();

    BigDecimal getBuyerPaidSelf();

    BigDecimal getSellerPaidSystem();

    BigDecimal getBuyerPaidActual();
  }

  @Query(
      "select r.partnerName as partnerName, sum(r.buyerPaidSelf) as totalRevenue "
          + "from OrderReconciliationResult r where r.jobId = :jobId "
          + "and (:from is null or r.paymentDate >= :from) "
          + "and (:to is null or r.paymentDate < :to) "
          + "group by r.partnerName")
  List<PartnerRevenueProjection> findPartnerRevenues(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  interface PartnerRevenueProjection {
    String getPartnerName();

    BigDecimal getTotalRevenue();
  }

  @Query(
      "select cast(r.paymentDate as date) as day, r.sellerId as sellerId, "
          + " sum(r.buyerPaidSelf) as buyerPaidSelf, "
          + " sum(r.buyerPaidActual) as buyerPaidActual, "
          + " sum(r.diff) as diff "
          + " from OrderReconciliationResult r "
          + " where r.jobId = :jobId and r.buyerPaidActual is not null and r.paymentDate is not null "
          + " and (:from is null or r.paymentDate >= :from) "
          + " and (:to is null or r.paymentDate < :to) "
          + " group by cast(r.paymentDate as date), r.sellerId "
          + " order by cast(r.paymentDate as date) asc, r.sellerId asc")
  List<SellerDailySummaryProjection> findSellerDailySummaries(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  interface SellerDailySummaryProjection {
    java.time.LocalDate getDay();

    String getSellerId();

    BigDecimal getBuyerPaidSelf();

    BigDecimal getBuyerPaidActual();

    BigDecimal getDiff();
  }
}
