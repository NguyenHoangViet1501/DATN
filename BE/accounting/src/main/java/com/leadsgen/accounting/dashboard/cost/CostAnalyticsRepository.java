package com.leadsgen.accounting.dashboard.cost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import jakarta.persistence.QueryHint;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Truy vấn READ-ONLY cho dashboard giá vốn và lợi nhuận gộp.
 *
 * <p><b>Gộp theo KIỆN:</b> số xưởng báo ({@code total_amount}), số tự tính theo kiện ({@code
 * pkg_*}) và chênh lệch ({@code *_diff}) được lặp lại trên MỌI dòng của kiện — cộng theo dòng sẽ
 * nhân đôi / nhân ba. Vì vậy gộp mỗi (kỳ, kiện) còn 1 dòng trước.
 *
 * <p><b>Khử trùng giữa các kỳ:</b> nhập lại cùng file tạo kỳ mới, nên một kiện có thể nằm ở nhiều
 * kỳ. {@code ROW_NUMBER() OVER (PARTITION BY package_id)} giữ bản của kỳ mới nhất (hoàn thành / cập
 * nhật gần nhất) — cùng quy tắc với dashboard doanh thu.
 *
 * <p>Native query (window function) — không diễn đạt được bằng JPQL. Timeout 8000 ms theo SLA
 * Report API (§1.11). {@code to} là mốc LOẠI TRỪ.
 *
 * <p><b>Chỉ kỳ ĐÃ HOÀN THÀNH</b> (cả giá vốn lẫn doanh thu): số của kỳ đang mở còn bị sửa, đưa lên
 * báo cáo sẽ lệch với số chốt cuối cùng.
 */
public interface CostAnalyticsRepository extends Repository<SupplierCostRecord, Long> {

  String REPORT_TIMEOUT_MS = "8000";

  /**
   * Các kiện của kỳ giá vốn đã hoàn thành trong khoảng ngày, mỗi kiện 1 hàng: [package_id,
   * order_id, seller_id, workshop_tag, invoice_no, ngày thanh toán, recon_status, tự tính, xưởng
   * tính, base/ship/label/tax/total diff, refund]. Diff = tự tính − xưởng: ÂM nghĩa là xưởng tính
   * THỪA.
   */
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  @Query(
      nativeQuery = true,
      value =
          "SELECT k.package_id, k.order_id, k.seller_id, k.tag, k.invoice_no, DATE(k.payment_date),"
              + " k.status, k.self_total, k.ws_total, k.base_diff, k.ship_diff, k.label_diff,"
              + " k.tax_diff, k.total_diff, k.refund"
              + " FROM ("
              + "  SELECT p.*, ROW_NUMBER() OVER (PARTITION BY p.package_id"
              + "    ORDER BY p.job_ts DESC, p.job_id DESC) AS rn"
              + "  FROM ("
              + "   SELECT c.import_job_id AS job_id, c.package_id AS package_id,"
              + "     MAX(COALESCE(j.completed_at, j.updated_at, j.created_at)) AS job_ts,"
              + "     MAX(c.order_id) AS order_id, MAX(c.seller_id) AS seller_id,"
              + "     MAX(c.workshop_tag) AS tag, MAX(c.invoice_no) AS invoice_no,"
              + "     MIN(c.payment_date) AS payment_date, MAX(c.recon_status) AS status,"
              + "     MAX(c.pkg_self_total) AS self_total, MAX(c.total_amount) AS ws_total,"
              + "     MAX(c.base_diff) AS base_diff, MAX(c.ship_diff) AS ship_diff,"
              + "     MAX(c.label_diff) AS label_diff, MAX(c.tax_diff) AS tax_diff,"
              + "     MAX(c.total_diff) AS total_diff, MAX(c.refund_total_amount) AS refund"
              + "   FROM supplier_cost_records c"
              + "   JOIN supplier_cost_import_jobs j ON j.id = c.import_job_id"
              + "   WHERE j.deleted = 0 AND j.completed = 1"
              + "     AND c.package_id <> ''"
              + "   GROUP BY c.import_job_id, c.package_id"
              + "  ) p"
              + " ) k"
              + " WHERE k.rn = 1 AND k.payment_date >= :from AND k.payment_date < :to")
  List<Object[]> findPackages(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

  /**
   * Doanh thu theo đơn của các kỳ doanh thu ĐÃ HOÀN THÀNH (cùng nguồn với dashboard doanh thu), mỗi
   * đơn 1 hàng: [order_id, seller_id, ngày thanh toán, buyer paid tự tính, buyer paid thực tế].
   */
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = REPORT_TIMEOUT_MS))
  @Query(
      nativeQuery = true,
      value =
          "SELECT v.order_id, v.seller_id, DATE(v.payment_date), v.buyer_paid_self,"
              + " v.buyer_paid_actual"
              + " FROM ("
              + "  SELECT r.order_id, r.seller_id, r.payment_date, r.buyer_paid_self,"
              + "   r.buyer_paid_actual, ROW_NUMBER() OVER (PARTITION BY r.order_id"
              + "   ORDER BY COALESCE(j.completed_at, j.updated_at, j.created_at) DESC, r.id DESC)"
              + "   AS rn"
              + "  FROM order_reconciliation_results r"
              + "  JOIN sale_report_import_jobs j ON j.id = r.job_id"
              + "  WHERE j.completed = 1 AND r.payment_date >= :from AND r.payment_date < :to"
              + " ) v"
              + " WHERE v.rn = 1")
  List<Object[]> findCompletedRevenueOrders(
      @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
