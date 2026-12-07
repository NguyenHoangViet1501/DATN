package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi snapshot đối soát theo từng dòng line-item. */
public interface OrderReconciliationLineResultRepository
    extends JpaRepository<OrderReconciliationLineResult, Long> {

  /** Toàn bộ dòng đối soát của 1 job — lịch sử thay đổi chụp trạng thái trước / sau mỗi đợt. */
  List<OrderReconciliationLineResult> findByJobId(UUID jobId);

  /** Dòng đối soát của các order trong 1 job (sắp ổn định để FE ghép theo line key). */
  List<OrderReconciliationLineResult>
      findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
          UUID jobId, Collection<String> orderIds);

  /**
   * order_id (distinct) của job có ÍT NHẤT 1 dòng đã sửa tay — để đối soát lại theo bảng giá mới BỎ
   * QUA các đơn này (số kế toán đã chốt tay, không được ghi đè bằng giá tính lại).
   */
  @Query(
      "select distinct l.orderId from OrderReconciliationLineResult l"
          + " where l.jobId = :jobId and l.manuallyEdited = true")
  List<String> findManuallyEditedOrderIds(@Param("jobId") UUID jobId);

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
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:status is null or r.status = :status))")
  BigDecimal sumTierDiffT6T0(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to);

  /**
   * Tổng Lệch T6−T0 GOM THEO seller cho báo cáo theo seller. tier_diff_t6_t0 ở cấp dòng nên join
   * với order (cùng job + order_id) để lấy seller_id và áp đúng bộ lọc của báo cáo seller: chỉ đơn
   * ĐÃ có payment ({@code buyerPaidActual} != null) và trong khoảng payment_date ({@code
   * from}/{@code to} = null thì bỏ điều kiện; {@code to} là mốc loại trừ). Mỗi order chỉ có 1 dòng
   * order tương ứng nên line không bị nhân bản khi join.
   */
  @Query(
      "select r.sellerId as sellerId, coalesce(sum(l.tierDiffT6T0), 0) as tierDiffT6T0"
          + " from OrderReconciliationLineResult l, OrderReconciliationResult r"
          + " where l.jobId = :jobId and r.jobId = :jobId and l.orderId = r.orderId"
          + " and r.buyerPaidActual is not null"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " group by r.sellerId")
  List<SellerTierDiffProjection> findSellerTierDiffT6T0(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  interface SellerTierDiffProjection {
    String getSellerId();

    BigDecimal getTierDiffT6T0();
  }

  /**
   * Xoá snapshot dòng cũ của job trước khi ghi lại (idempotent). Bulk DML (chạy ngay) để DELETE thực
   * thi TRƯỚC các INSERT khi tính lại trên job đã có snapshot (tránh đụng khoá trùng).
   */
  @Modifying
  @Transactional
  @Query("delete from OrderReconciliationLineResult r where r.jobId = :jobId")
  void deleteByJobId(@Param("jobId") UUID jobId);

  /**
   * Xoá dòng snapshot của MỘT SỐ order trong job (bulk DML) — dùng khi tính lại phạm vi hẹp (remake)
   * để không đụng dòng/sửa tay của order khác và tránh xoá toàn bộ.
   */
  @Modifying
  @Transactional
  @Query("delete from OrderReconciliationLineResult r where r.jobId = :jobId and r.orderId in :orderIds")
  void deleteByJobIdAndOrderIdIn(
      @Param("jobId") UUID jobId, @Param("orderIds") Collection<String> orderIds);

  @Query(
      "select r.partnerName as partnerName, sum(l.qty) as totalQuantity "
          + "from OrderReconciliationLineResult l, OrderReconciliationResult r "
          + "where l.jobId = :jobId and r.jobId = :jobId and l.orderId = r.orderId "
          + "and (:from is null or r.paymentDate >= :from) "
          + "and (:to is null or r.paymentDate < :to) "
          + "group by r.partnerName")
  List<PartnerQuantityProjection> findPartnerQuantities(
      @Param("jobId") UUID jobId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  interface PartnerQuantityProjection {
    String getPartnerName();

    Long getTotalQuantity();
  }
}
