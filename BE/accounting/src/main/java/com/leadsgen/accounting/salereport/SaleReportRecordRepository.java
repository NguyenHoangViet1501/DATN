package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Lưu/đọc line-item Sale report. Upsert theo khóa nghiệp vụ 4 cột. */
public interface SaleReportRecordRepository extends JpaRepository<SaleReportRecord, Long> {

  /**
   * Upsert theo TỪNG JOB: khoá (import_job_id, order, package, seq, sku). Re-import file giống nhau
   * tạo JOB mới → bộ dòng riêng, KHÔNG ghi đè job cũ (giữ lịch sử từng lần import).
   */
  Optional<SaleReportRecord> findByImportJobIdAndOrderIdAndPackageIdAndShippingSeqAndSku(
      UUID importJobId, String orderId, String packageId, String shippingSeq, String sku);

  /**
   * Danh sách order_id (distinct) của 1 job — phân trang theo ORDER để gom hiển thị. Lọc theo
   * partner_name khi {@code partner} != null (null = mọi partner). Lọc theo trạng thái đối soát khi
   * {@code status} != null (MATCHED/MISMATCH/MISSING_PRICE) qua snapshot order_reconciliation_results.
   */
  @Query(
      "select distinct r.orderId from SaleReportRecord r where r.importJobId = :jobId"
          + " and (:partner is null or r.partnerName = :partner)"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:status is null or exists ("
          + "   select 1 from OrderReconciliationResult o"
          + "   where o.jobId = r.importJobId and o.orderId = r.orderId and o.status = :status))")
  Page<String> findDistinctOrderIdsByImportJobId(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      Pageable pageable);

  /** Tên partner (distinct, đã sắp) có trong 1 job — đổ vào dropdown lọc trên trang chi tiết. */
  @Query(
      "select distinct r.partnerName from SaleReportRecord r where r.importJobId = :jobId"
          + " and r.partnerName is not null order by r.partnerName")
  List<String> findDistinctPartnerNames(@Param("jobId") UUID jobId);

  /** Tất cả order_id (distinct) của 1 job — dùng khi tính & ghi snapshot đối soát toàn bộ. */
  @Query(
      "select distinct r.orderId from SaleReportRecord r where r.importJobId = :jobId"
          + " order by r.orderId")
  List<String> findDistinctOrderIds(@Param("jobId") UUID jobId);

  /** Line-item của các order trong 1 job (đã sắp để gom ổn định). */
  List<SaleReportRecord>
      findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
          UUID importJobId, Collection<String> orderIds);

  /** Doanh thu theo NGÀY payment_date của 1 job (gom seller_paid). */
  @Query(
      "select cast(r.paymentDate as date) as day,"
          + " count(distinct r.orderId) as orderCount,"
          + " coalesce(sum(r.sellerPaid), 0) as sellerPaidTotal"
          + " from SaleReportRecord r where r.importJobId = :jobId"
          + " group by cast(r.paymentDate as date) order by cast(r.paymentDate as date)")
  List<RevenueByDayView> revenueByDay(@Param("jobId") UUID jobId);

  /** Projection cho doanh thu theo ngày. */
  interface RevenueByDayView {
    java.time.LocalDate getDay();

    long getOrderCount();

    java.math.BigDecimal getSellerPaidTotal();
  }
}
