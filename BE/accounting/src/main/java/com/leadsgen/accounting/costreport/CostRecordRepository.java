package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Lưu/đọc dòng giá vốn. Upsert theo khóa nghiệp vụ (job, order, package, burger_sku, sup_sku). */
public interface CostRecordRepository extends JpaRepository<CostRecord, Long> {

  /**
   * Upsert theo TỪNG JOB: re-import file giống nhau tạo JOB mới → bộ dòng riêng, KHÔNG ghi đè job
   * cũ (giữ lịch sử từng lần import).
   */
  Optional<CostRecord> findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
      UUID importJobId,
      String orderId,
      String packageId,
      String burgerSku,
      String supSku,
      String shippingSeq);

  /**
   * Cùng khoá nghiệp vụ nhưng BỎ {@code shipping_seq} — dùng làm phương án dự phòng khi upsert.
   *
   * <p>{@code shipping_seq} do {@code ROW_NUMBER()} của query sinh ra, mà thứ tự xếp hạng có thể
   * ĐỔI giữa 2 lần chạy khi nhiều dòng cùng phí ship (hoà nhau, không có tiêu chí phá hoà). Khớp
   * cứng theo seq thì cùng một line-item sẽ bị coi là dòng mới → nhân đôi dữ liệu. Chỉ dùng khi tìm
   * ra ĐÚNG 1 dòng, còn nhiều dòng thì vẫn phải khớp theo seq để không cập nhật nhầm kiện.
   */
  List<CostRecord> findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSku(
      UUID importJobId, String orderId, String packageId, String burgerSku, String supSku);

  /** Toàn bộ dòng của 1 job — để bổ sung dữ liệu xưởng (khớp theo PackageID). */
  List<CostRecord> findByImportJobId(UUID importJobId);

  /**
   * Đếm số PACKAGE (distinct order+package) theo trạng thái đối soát cho tập job — 1 query cho cả
   * trang lịch sử (tránh N+1). Mỗi phần tử: [import_job_id (UUID), recon_status (ReconStatus), count].
   */
  @Query(
      "select r.importJobId, r.reconStatus, count(distinct concat(r.orderId, '|', r.packageId)) "
          + "from CostRecord r where r.importJobId in :jobIds "
          + "group by r.importJobId, r.reconStatus")
  List<Object[]> countPackagesByStatus(@Param("jobIds") java.util.Collection<UUID> jobIds);

  /**
   * Dòng giá vốn của 1 job (phân trang phẳng), sắp ổn định để hiển thị. Lọc theo order id (chứa),
   * trạng thái đối soát, khoảng payment_date [from, to) và danh sách GHI CHÚ. Tham số null → bỏ
   * qua điều kiện đó.
   *
   * <p>Ghi chú nằm ở bảng riêng nên phải join thẳng entity (note theo cặp order + package). Bộ lọc
   * ghi chú bật/tắt bằng {@code noteFilterSize} thay vì kiểm tra {@code :notes is null}: JPQL
   * không nhận danh sách rỗng trong {@code in (...)}, nên khi tắt vẫn phải truyền 1 phần tử giả.
   */
  @Query(
      "select r from CostRecord r"
          + " left join CostRecordNote n on n.jobId = r.importJobId"
          + "   and n.orderId = r.orderId and n.packageId = r.packageId"
          + " where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:noteFilterSize = 0 or coalesce(n.note, '') in (:notes))"
          + " order by r.orderId asc, r.packageId asc, r.burgerSku asc, r.supSku asc")
  Page<CostRecord> findByImportJobId(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") ReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("notes") List<String> notes,
      @Param("noteFilterSize") int noteFilterSize,
      Pageable pageable);

  /**
   * Các ghi chú KHÁC NHAU của 1 job — nguồn cho dropdown lọc cột "Ghi chú". Gồm cả chuỗi rỗng nếu
   * có package chưa ghi chú, để người dùng lọc riêng nhóm chưa ghi chú.
   */
  @Query(
      "select distinct coalesce(n.note, '') from CostRecord r"
          + " left join CostRecordNote n on n.jobId = r.importJobId"
          + "   and n.orderId = r.orderId and n.packageId = r.packageId"
          + " where r.importJobId = :jobId"
          + " order by coalesce(n.note, '')")
  List<String> findDistinctNotes(@Param("jobId") UUID jobId);

  /**
   * Số liệu gom theo TỪNG PACKAGE cho toàn bộ dòng khớp bộ lọc (KHÔNG phân trang) — để dựng hàng
   * TỔNG của cả bộ lọc thay vì chỉ trang đang xem.
   *
   * <p>Hai loại cột phải gộp KHÁC nhau:
   *
   * <ul>
   *   <li>cột theo DÒNG ({@code sup_*}) → {@code sum} trong package;
   *   <li>cột theo PACKAGE ({@code pkg_*}, số xưởng, chênh lệch) → {@code max} vì giá trị LẶP y
   *       nhau trên mọi dòng của package; {@code sum} sẽ nhân lên theo số dòng.
   * </ul>
   *
   * Bộ lọc giữ ĐÚNG như {@link #findByImportJobId} để tổng luôn khớp bảng đang xem.
   */
  @Query(
      "select sum(r.supCost) as supCost, sum(r.supShippingFee) as supShippingFee,"
          + " sum(r.supLabelCost) as supLabelCost, sum(r.supTaxCost) as supTaxCost,"
          + " max(r.pkgBaseCms) as pkgBaseCms, max(r.baseCost) as baseCost,"
          + " max(r.baseDiff) as baseDiff,"
          + " max(r.pkgShipCms) as pkgShipCms, max(r.shippingFee) as shippingFee,"
          + " max(r.shipDiff) as shipDiff,"
          + " max(r.pkgLabelCms) as pkgLabelCms, max(r.labelFee) as labelFee,"
          + " max(r.labelDiff) as labelDiff,"
          + " max(r.pkgTaxCms) as pkgTaxCms, max(r.taxCost) as taxCost, max(r.taxDiff) as taxDiff,"
          + " max(r.totalCms) as totalCms, max(r.totalAmount) as totalAmount,"
          + " max(r.totalDiff) as totalDiff"
          + " from CostRecord r"
          + " left join CostRecordNote n on n.jobId = r.importJobId"
          + "   and n.orderId = r.orderId and n.packageId = r.packageId"
          + " where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:noteFilterSize = 0 or coalesce(n.note, '') in (:notes))"
          + " group by r.orderId, r.packageId")
  List<PackageTotalProjection> findPackageTotals(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") ReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("notes") List<String> notes,
      @Param("noteFilterSize") int noteFilterSize);

  /** Số liệu 1 package (đã gom) — service cộng dồn các package lại thành hàng TỔNG. */
  interface PackageTotalProjection {
    java.math.BigDecimal getSupCost();

    java.math.BigDecimal getSupShippingFee();

    java.math.BigDecimal getSupLabelCost();

    java.math.BigDecimal getSupTaxCost();

    java.math.BigDecimal getPkgBaseCms();

    java.math.BigDecimal getBaseCost();

    java.math.BigDecimal getBaseDiff();

    java.math.BigDecimal getPkgShipCms();

    java.math.BigDecimal getShippingFee();

    java.math.BigDecimal getShipDiff();

    java.math.BigDecimal getPkgLabelCms();

    java.math.BigDecimal getLabelFee();

    java.math.BigDecimal getLabelDiff();

    java.math.BigDecimal getPkgTaxCms();

    java.math.BigDecimal getTaxCost();

    java.math.BigDecimal getTaxDiff();

    java.math.BigDecimal getTotalCms();

    java.math.BigDecimal getTotalAmount();

    java.math.BigDecimal getTotalDiff();
  }

  /** Danh sách invoice_no distinct (không rỗng) của 1 job — nguồn cho dropdown lọc hóa đơn. */
  @Query(
      "select distinct r.invoiceNo from CostRecord r"
          + " where r.importJobId = :jobId and r.invoiceNo is not null and r.invoiceNo <> ''"
          + " order by r.invoiceNo asc")
  List<String> findDistinctInvoiceNos(@Param("jobId") UUID jobId);
}
