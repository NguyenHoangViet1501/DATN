package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import java.time.LocalDateTime;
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
   * partner khi {@code partner} != null (null = mọi partner): khớp theo partner CẤP ĐƠN trong
   * snapshot order_reconciliation_results (KHÔNG theo từng line của SaleReportRecord) — để đồng
   * nhất với cột giá (cũng lọc theo {@code OrderReconciliationResult.partnerName}). Tránh đơn nhiều
   * partner (vd 1 line Beeful + 3 line Swift POD) bị kéo ra khi lọc partner phụ rồi mất hết giá.
   * Lọc theo trạng thái đối soát khi {@code status} != null (MATCHED/MISMATCH/MISSING_PRICE) qua
   * cùng snapshot. Lọc theo {@code sellerId} khi != null (null = mọi seller) — dùng cho tab xem
   * chênh lệch giá theo tier (chỉ đơn của 1 seller).
   */
  @Query(
      "select distinct r.orderId from SaleReportRecord r where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:sellerId is null or r.sellerId = :sellerId)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:partner is null or exists ("
          + "   select 1 from OrderReconciliationResult op"
          + "   where op.jobId = r.importJobId and op.orderId = r.orderId and op.partnerName = :partner))"
          + " and (:status is null or exists ("
          + "   select 1 from OrderReconciliationResult o"
          + "   where o.jobId = r.importJobId and o.orderId = r.orderId and o.status = :status))")
  Page<String> findDistinctOrderIdsByImportJobId(
      @Param("jobId") UUID jobId,
      @Param("partner") String partner,
      @Param("status") String status,
      @Param("orderId") String orderId,
      @Param("sellerId") String sellerId,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);

  /** Tất cả order_id (distinct) của 1 job — dùng đối chiếu file refund có khớp đơn nào của job không. */
  @Query("select distinct r.orderId from SaleReportRecord r where r.importJobId = :jobId")
  List<String> findOrderIdsByImportJobId(@Param("jobId") UUID jobId);

  /** Tên partner (distinct, đã sắp) có trong 1 job — đổ vào dropdown lọc trên trang chi tiết. */
  @Query(
      "select distinct r.partnerName from SaleReportRecord r where r.importJobId = :jobId"
          + " and r.partnerName is not null order by r.partnerName")
  List<String> findDistinctPartnerNames(@Param("jobId") UUID jobId);

  /** Line-item của các order trong 1 job (đã sắp để gom ổn định). */
  List<SaleReportRecord> findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
      UUID importJobId, Collection<String> orderIds);

  /**
   * TOÀN BỘ line-item của 1 job (đã sắp) — nạp 1 lần khi tính & ghi snapshot đối soát để không phải
   * loadPrices lặp lại mỗi chunk. Đi theo unique index (import_job_id, order_id, package_id,
   * shipping_seq, sku) nên không filesort.
   */
  List<SaleReportRecord> findByImportJobIdOrderByOrderIdAscPackageIdAscShippingSeqAsc(
      UUID importJobId);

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

  @Query("select distinct r.sellerId, r.sellerEmail from SaleReportRecord r"
      + " where r.importJobId = :jobId and r.sellerId is not null and r.sellerEmail is not null")
  List<Object[]> findSellerEmailsByJobId(@Param("jobId") UUID jobId);
}
