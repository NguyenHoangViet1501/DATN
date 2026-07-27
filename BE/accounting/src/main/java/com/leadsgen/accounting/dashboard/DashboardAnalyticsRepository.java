package com.leadsgen.accounting.dashboard;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import jakarta.persistence.QueryHint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Truy vấn gộp READ-ONLY cho Dashboard analytics. Tất cả đi qua cùng một bảng dẫn xuất {@link
 * #DEDUP_BASE} nên mọi con số trên dashboard chắc chắn cùng một tập đơn.
 *
 * <p><b>Vì sao phải khử trùng:</b> re-import cùng một kỳ tạo JOB MỚI với bộ snapshot riêng (xem
 * {@code SaleReportRecordRepository}), nên một order có thể tồn tại ở nhiều job. Dashboard gộp qua
 * nhiều job nên cộng thẳng sẽ đếm 2 lần. {@code ROW_NUMBER() OVER (PARTITION BY order_id)} giữ lại
 * bản của job HOÀN THÀNH gần nhất (theo completed_at, rồi updated_at/created_at, cuối cùng id để
 * kết quả tất định).
 *
 * <p><b>Quy ước tham số</b> (native query nên tránh tham số NULL để không phụ thuộc cách driver suy
 * kiểu): {@code sellerId} chuỗi rỗng = không lọc; lọc xưởng dùng cặp {@code allPartners} (1 = không
 * lọc) + {@code partnerNames} (danh sách tên xưởng THÔ, KHÔNG BAO GIỜ rỗng) — vì FE gửi lên tên
 * xưởng đã gộp theo tag (sup) còn DB lưu tên thô, service phải nở sup → danh sách tên thô trước khi
 * gọi. {@code from}/{@code to} luôn có giá trị (service suy từ period), {@code to} là mốc LOẠI TRỪ.
 *
 * <p>Native query (window function + bảng dẫn xuất) — không diễn đạt được bằng JPQL. Timeout 8000ms
 * theo SLA Report API (§1.11).
 */
public interface DashboardAnalyticsRepository extends Repository<OrderReconciliationResult, Long> {

  /** Timeout cho truy vấn báo cáo (ms) — §1.11. */
  String REPORT_TIMEOUT_MS = "8000";

  /**
   * Bảng dẫn xuất "1 order = 1 dòng" đã áp bộ lọc kỳ/seller/xưởng. Người gọi luôn thêm {@code WHERE
   * b.rn = 1} để chỉ giữ bản mới nhất.
   */
  String DEDUP_BASE =
      "SELECT r.id AS id, r.job_id AS job_id, r.order_id AS order_id, r.seller_id AS seller_id,"
          + " r.partner_name AS partner_name, r.payment_date AS payment_date, r.status AS status,"
          + " r.buyer_paid_self AS buyer_paid_self, r.buyer_paid_actual AS buyer_paid_actual,"
          + " r.seller_paid_system AS seller_paid_system, r.scan_self AS scan_self,"
          + " r.tier_diff_t6_t0 AS tier_diff_t6_t0, r.diff AS diff,"
          + " ROW_NUMBER() OVER (PARTITION BY r.order_id ORDER BY"
          + "   COALESCE(j.completed_at, j.updated_at, j.created_at) DESC, r.id DESC) AS rn"
          + " FROM order_reconciliation_results r"
          + " JOIN sale_report_import_jobs j ON j.id = r.job_id"
          + " WHERE j.completed = 1"
          + " AND r.payment_date >= :from AND r.payment_date < :to"
          + " AND (:sellerId = '' OR r.seller_id = :sellerId)"
          + " AND (:allPartners = 1 OR r.partner_name IN (:partnerNames))";

  /** Buyer Paid CMS theo định nghĩa báo cáo Seller: seller_paid_system + scan_self. */
  String CMS_EXPR = "COALESCE(b.seller_paid_system, 0) + COALESCE(b.scan_self, 0)";

  /** Các job thực sự đóng góp đơn cho kỳ — dùng chọn đúng bộ refund đã import kèm job đó. */
  String CONTRIBUTING_JOBS = "SELECT DISTINCT b.job_id FROM (" + DEDUP_BASE + ") b WHERE b.rn = 1";

  /**
   * KPI tổng quan — 1 hàng: [totalOrders, Σ actual, Σ self, Σ cms, Σ tierDiff, matched, mismatch,
   * missingPrice, noPayment, Σ|diff| của đơn MISMATCH].
   */
  @Query(
      value =
          "SELECT COUNT(*),"
              + " COALESCE(SUM(b.buyer_paid_actual), 0),"
              + " COALESCE(SUM(b.buyer_paid_self), 0),"
              + " COALESCE(SUM("
              + CMS_EXPR
              + "), 0),"
              + " COALESCE(SUM(b.tier_diff_t6_t0), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MATCHED' THEN 1 ELSE 0 END), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MISMATCH' THEN 1 ELSE 0 END), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MISSING_PRICE' THEN 1 ELSE 0 END), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'NO_PAYMENT' THEN 1 ELSE 0 END), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MISMATCH' THEN ABS(COALESCE(b.diff, 0))"
              + "   ELSE 0 END), 0)"
              + " FROM ("
              + DEDUP_BASE
              + ") b WHERE b.rn = 1",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> summarize(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames);

  /** Số đơn + Σ buyer_paid_actual theo từng trạng thái — mỗi hàng: [status, count, amount]. */
  @Query(
      value =
          "SELECT b.status, COUNT(*), COALESCE(SUM(b.buyer_paid_actual), 0)"
              + " FROM ("
              + DEDUP_BASE
              + ") b WHERE b.rn = 1 GROUP BY b.status",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> countByStatus(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames);

  /**
   * Số liệu theo TỪNG NGÀY (service gom lại thành ngày/tuần/tháng tuỳ period). Mỗi hàng: [day, Σ
   * actual, Σ self, Σ cms, Σ tierDiff, orderCount].
   */
  @Query(
      value =
          "SELECT DATE(b.payment_date),"
              + " COALESCE(SUM(b.buyer_paid_actual), 0),"
              + " COALESCE(SUM(b.buyer_paid_self), 0),"
              + " COALESCE(SUM("
              + CMS_EXPR
              + "), 0),"
              + " COALESCE(SUM(b.tier_diff_t6_t0), 0),"
              + " COUNT(*)"
              + " FROM ("
              + DEDUP_BASE
              + ") b WHERE b.rn = 1"
              + " GROUP BY DATE(b.payment_date) ORDER BY DATE(b.payment_date)",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> sumByDay(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames);

  /**
   * Xếp hạng seller theo doanh thu tự tính. Mỗi hàng: [sellerId, Σ self, Σ actual, Σ cms, Σ
   * tierDiff, totalOrders, matched, mismatch]. Số dòng chặn bằng {@code pageable} (§1.11 — không
   * bao giờ trả toàn bảng).
   */
  @Query(
      value =
          "SELECT b.seller_id,"
              + " COALESCE(SUM(b.buyer_paid_self), 0) AS revenue,"
              + " COALESCE(SUM(b.buyer_paid_actual), 0),"
              + " COALESCE(SUM("
              + CMS_EXPR
              + "), 0),"
              + " COALESCE(SUM(b.tier_diff_t6_t0), 0),"
              + " COUNT(*),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MATCHED' THEN 1 ELSE 0 END), 0),"
              + " COALESCE(SUM(CASE WHEN b.status = 'MISMATCH' THEN 1 ELSE 0 END), 0)"
              + " FROM ("
              + DEDUP_BASE
              + ") b WHERE b.rn = 1 AND b.seller_id IS NOT NULL"
              + " GROUP BY b.seller_id ORDER BY revenue DESC",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> topSellers(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames,
      Pageable pageable);

  /** Doanh thu tự tính theo partner THÔ (service gộp về sup). Mỗi hàng: [partnerName, Σ self]. */
  @Query(
      value =
          "SELECT b.partner_name, COALESCE(SUM(b.buyer_paid_self), 0)"
              + " FROM ("
              + DEDUP_BASE
              + ") b WHERE b.rn = 1 GROUP BY b.partner_name",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> revenueByPartner(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames);

  /**
   * Số lượng sản phẩm theo partner THÔ — qty nằm ở snapshot DÒNG nên join về đúng (job, order) đã
   * chọn ở bước khử trùng. Mỗi hàng: [partnerName, Σ qty].
   */
  @Query(
      value =
          "SELECT b.partner_name, COALESCE(SUM(l.qty), 0)"
              + " FROM ("
              + DEDUP_BASE
              + ") b"
              + " JOIN order_reconciliation_line_results l"
              + "   ON l.job_id = b.job_id AND l.order_id = b.order_id"
              + " WHERE b.rn = 1 GROUP BY b.partner_name",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> quantityByPartner(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames);

  /**
   * Refund theo partner THÔ của các job đóng góp đơn cho kỳ. KHÔNG lọc xưởng ở SQL: tên xưởng trong
   * file refund là tên thô riêng của file, service gộp về sup rồi mới đối chiếu bộ lọc. Mỗi hàng:
   * [partnerName, Σ quantity, Σ amount]. {@code toDate} là mốc LOẠI TRỪ.
   */
  @Query(
      value =
          "SELECT rf.partner_name, COALESCE(SUM(rf.quantity), 0), COALESCE(SUM(rf.amount), 0)"
              + " FROM refund_records rf"
              + " WHERE rf.partner_name IS NOT NULL"
              + " AND rf.refund_date >= :fromDate AND rf.refund_date < :toDate"
              + " AND rf.job_id IN ("
              + CONTRIBUTING_JOBS
              + ") GROUP BY rf.partner_name",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> refundByPartner(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate);

  /**
   * Refund theo NGÀY + partner THÔ (cho đường "Doanh thu sau refund" của biểu đồ; service gộp sup
   * và áp bộ lọc xưởng). Mỗi hàng: [day, partnerName, Σ amount].
   */
  @Query(
      value =
          "SELECT rf.refund_date, rf.partner_name, COALESCE(SUM(rf.amount), 0)"
              + " FROM refund_records rf"
              + " WHERE rf.refund_date >= :fromDate AND rf.refund_date < :toDate"
              + " AND rf.job_id IN ("
              + CONTRIBUTING_JOBS
              + ") GROUP BY rf.refund_date, rf.partner_name",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<Object[]> refundByDay(
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("sellerId") String sellerId,
      @Param("allPartners") int allPartners,
      @Param("partnerNames") Collection<String> partnerNames,
      @Param("fromDate") LocalDate fromDate,
      @Param("toDate") LocalDate toDate);

  /**
   * Seller (distinct) có đơn trong kỳ — đổ dropdown lọc. Không cần khử trùng vì chỉ lấy danh sách
   * mã, không cộng tiền.
   */
  @Query(
      value =
          "SELECT DISTINCT r.seller_id FROM order_reconciliation_results r"
              + " JOIN sale_report_import_jobs j ON j.id = r.job_id"
              + " WHERE j.completed = 1 AND r.seller_id IS NOT NULL"
              + " AND r.payment_date >= :from AND r.payment_date < :to",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<String> distinctSellerIds(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  /** Tên partner THÔ (distinct) có đơn trong kỳ — service gộp về sup rồi mới trả FE. */
  @Query(
      value =
          "SELECT DISTINCT r.partner_name FROM order_reconciliation_results r"
              + " JOIN sale_report_import_jobs j ON j.id = r.job_id"
              + " WHERE j.completed = 1 AND r.partner_name IS NOT NULL"
              + " AND r.payment_date >= :from AND r.payment_date < :to",
      nativeQuery = true)
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  List<String> distinctPartnerNames(
      @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  /**
   * Email của seller (report chỉ mang seller_id) — tra ở bảng tier nhỏ thay vì quét
   * sale_report_records. Mỗi hàng: [sellerId, sellerEmail].
   */
  @Query(
      value =
          "SELECT s.seller_id, MAX(s.seller_email) FROM seller_tier_history s"
              + " WHERE s.deleted = 0 AND s.seller_email IS NOT NULL"
              + " AND s.seller_id IN (:sellerIds) GROUP BY s.seller_id",
      nativeQuery = true)
  List<Object[]> sellerEmails(@Param("sellerIds") Collection<String> sellerIds);
}
