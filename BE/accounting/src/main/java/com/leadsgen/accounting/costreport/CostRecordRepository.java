package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import jakarta.persistence.QueryHint;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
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
   * trang lịch sử (tránh N+1). Mỗi phần tử: [import_job_id (UUID), recon_status (ReconStatus),
   * count].
   */
  @Query(
      "select r.importJobId, r.reconStatus, count(distinct concat(r.orderId, '|', r.packageId)) "
          + "from CostRecord r where r.importJobId in :jobIds "
          + "group by r.importJobId, r.reconStatus")
  List<Object[]> countPackagesByStatus(@Param("jobIds") java.util.Collection<UUID> jobIds);

  /**
   * Dòng giá vốn của 1 job (phân trang phẳng), sắp ổn định để hiển thị. Lọc theo order id (chứa),
   * trạng thái đối soát, khoảng payment_date [from, to) và danh sách GHI CHÚ. Tham số null → bỏ qua
   * điều kiện đó.
   *
   * <p>Ghi chú nằm ở bảng riêng nên phải join thẳng entity (note theo cặp order + package). Bộ lọc
   * ghi chú bật/tắt bằng {@code noteFilterSize} thay vì kiểm tra {@code :notes is null}: JPQL không
   * nhận danh sách rỗng trong {@code in (...)}, nên khi tắt vẫn phải truyền 1 phần tử giả.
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

  /**
   * Số liệu theo XƯỞNG (hoá đơn) gom theo TỪNG PACKAGE của 1 job — nguồn cho tab "Tổng hợp
   * invoice". Service gom tiếp theo {@code invoice_no} thành từng thẻ hoá đơn.
   *
   * <p>Gom theo (order, package) chứ KHÔNG theo (invoice_no, order, package): số xưởng lặp y nhau
   * trên mọi dòng của package nên phải {@code max} một lần cho cả package. Nếu đưa {@code
   * invoice_no} vào {@code group by} mà các dòng của một package lại mang số hoá đơn khác nhau
   * (hoặc có dòng chưa có số) thì package đó tách thành nhiều nhóm và {@code max} bị cộng lặp. Vì
   * vậy hoá đơn của package lấy {@code min} (bỏ qua null) — cùng quy ước "lấy hoá đơn đầu" như
   * {@link #findInvoiceSources}.
   *
   * <p>Ngược lại {@code quantity} là cột theo DÒNG nên {@code sum}.
   *
   * <p>KHÔNG đọc bảng ghi chú: loại đơn (phải trả / hoàn / đã trả và hoàn) suy từ hai cột {@code
   * refund_total_amount} + {@code paid_and_refunded}. Trước đây nhận diện đơn hoàn bằng chữ
   * "refund" trong ghi chú, nhưng ghi chú là ô kế toán sửa được nên sửa một chữ là đổi tiền của cả
   * hoá đơn.
   *
   * <p>{@code paid_and_refunded} phải bọc {@code case when} vì HQL không cho {@code max()} trên
   * kiểu boolean; giá trị lặp trên mọi dòng của package nên {@code max} chính là cờ đó.
   */
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = "8000"))
  @Query(
      "select min(r.invoiceNo) as invoiceNo,"
          + " sum(r.quantity) as quantity, max(r.baseCost) as baseCost,"
          + " max(r.shippingFee) as shippingFee, max(r.labelFee) as labelFee,"
          + " max(r.taxCost) as taxCost, max(r.totalAmount) as totalAmount,"
          + " max(r.refundTotalAmount) as refundTotalAmount,"
          + " max(case when r.paidAndRefunded = true then 1 else 0 end) as paidAndRefunded"
          + " from CostRecord r"
          + " where r.importJobId = :jobId"
          + " group by r.orderId, r.packageId")
  List<InvoicePackageProjection> findInvoicePackages(@Param("jobId") UUID jobId);

  /** Số liệu xưởng của 1 package kèm hoá đơn + dấu hiệu tiền hoàn — service gom theo hoá đơn. */
  interface InvoicePackageProjection {
    /** null/rỗng = package chưa có số hoá đơn. */
    String getInvoiceNo();

    /** Tổng số lượng của các line-item trong package. */
    Long getQuantity();

    java.math.BigDecimal getBaseCost();

    java.math.BigDecimal getShippingFee();

    java.math.BigDecimal getLabelFee();

    java.math.BigDecimal getTaxCost();

    java.math.BigDecimal getTotalAmount();

    /**
     * Tiền HOÀN của package (tổng "Total amount" bên sheet refund của file xưởng); {@code null} =
     * package không có dòng refund, hoặc dữ liệu import trước khi có cột này.
     */
    java.math.BigDecimal getRefundTotalAmount();

    /** 1 = package có ở CẢ sheet invoice và sheet refund ("đã trả và refund"); 0 = không. */
    Integer getPaidAndRefunded();
  }

  /**
   * Hai dấu hiệu tiền hoàn của MỘT package — để biết ghi chú của nó có nhãn hệ thống phải giữ hay
   * không (xem {@code CostRecordServiceImpl.saveNote}).
   *
   * <p>Query gộp nên KHÔNG bao giờ rỗng: package không tồn tại thì trả 1 dòng toàn null → nơi gọi
   * hiểu là "không có tiền hoàn". Giá trị lặp trên mọi dòng của package nên {@code max} là giá trị
   * đó.
   */
  @Query(
      "select max(r.refundTotalAmount) as refundTotalAmount,"
          + " max(case when r.paidAndRefunded = true then 1 else 0 end) as paidAndRefunded"
          + " from CostRecord r"
          + " where r.importJobId = :jobId and r.orderId = :orderId"
          + "   and r.packageId = :packageId")
  RefundFlagProjection findRefundFlags(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId);

  /** Dấu hiệu tiền hoàn của 1 package; cả hai trường null/0 = package phải trả bình thường. */
  interface RefundFlagProjection {
    java.math.BigDecimal getRefundTotalAmount();

    Integer getPaidAndRefunded();
  }

  /** Danh sách invoice_no distinct (không rỗng) của 1 job — nguồn cho dropdown lọc hóa đơn. */
  @Query(
      "select distinct r.invoiceNo from CostRecord r"
          + " where r.importJobId = :jobId and r.invoiceNo is not null and r.invoiceNo <> ''"
          + " order by r.invoiceNo asc")
  List<String> findDistinctInvoiceNos(@Param("jobId") UUID jobId);

  /**
   * Nguồn HOÁ ĐƠN + số xưởng cho nút "Fill hoá đơn" của kỳ invoice theo tháng: gom theo cặp ({@code
   * order_id}, {@code package_id}) từ các lần ĐỐI SOÁT GIÁ VỐN đã hoàn thành, chỉ lấy dòng có
   * {@code payment_date} trong tháng của kỳ.
   *
   * <p>{@code cj.kind = 'COST_RECON'} là BẮT BUỘC: hai loại kỳ dùng chung bảng, bỏ điều kiện này
   * thì kỳ invoice theo tháng (sau khi hoàn thành) tự làm nguồn dữ liệu cho chính nó.
   *
   * <p>Lọc bằng HAI danh sách {@code orderIds} + {@code packageIds} của cùng một lô cặp, thay vì
   * {@code (order_id, package_id) in ((..),(..))}: dạng tuple không dùng được index, còn dạng này
   * chạy INDEX RANGE SCAN trên {@code idx_cost_record_order_package}. Đổi lại, một lô có thể lọt
   * cặp "lai" (order của cặp A ghép package của cặp B) nên service PHẢI khớp lại theo đúng cặp.
   *
   * <p>Số xưởng lặp y nhau trên mọi dòng của một package nên {@code max} chính là giá trị đó. Nếu
   * package xuất hiện ở nhiều lần đối soát với hoá đơn khác nhau thì {@code invoiceCount > 1} →
   * service cảnh báo (vẫn fill hoá đơn đầu, xem CostInvoiceFillService).
   */
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = "8000"))
  @Query(
      value =
          " select c.order_id as orderId, c.package_id as packageId,"
              + " min(c.invoice_no) as invoiceNo, count(distinct c.invoice_no) as invoiceCount,"
              + " max(c.partner) as partner, max(c.base_cost) as baseCost,"
              + " max(c.shipping_fee) as shippingFee, max(c.label_fee) as labelFee,"
              + " max(c.tax_cost) as taxCost, max(c.total_amount) as totalAmount,"
              + " max(c.refund_total_amount) as refundTotalAmount"
              + " from cost_records c"
              + " join cost_import_jobs cj on cj.id = c.import_job_id"
              + "   and cj.completed = 1 and cj.deleted = 0 and cj.kind = 'COST_RECON'"
              + " where c.order_id in (:orderIds) and c.package_id in (:packageIds)"
              + "   and c.payment_date >= :from and c.payment_date < :to"
              + "   and c.invoice_no is not null and c.invoice_no <> ''"
              + " group by c.order_id, c.package_id",
      nativeQuery = true)
  List<InvoiceSourceProjection> findInvoiceSources(
      @Param("orderIds") List<String> orderIds,
      @Param("packageIds") List<String> packageIds,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to);

  /**
   * Hoá đơn + số xưởng của 1 cặp (order, package), lấy từ các lần đối soát giá vốn ĐÃ HOÀN THÀNH.
   */
  interface InvoiceSourceProjection {
    String getOrderId();

    String getPackageId();

    String getInvoiceNo();

    /** Số hoá đơn KHÁC NHAU tìm được cho cặp này; > 1 → cảnh báo trùng. Native trả về số nguyên. */
    Number getInvoiceCount();

    String getPartner();

    java.math.BigDecimal getBaseCost();

    java.math.BigDecimal getShippingFee();

    java.math.BigDecimal getLabelFee();

    java.math.BigDecimal getTaxCost();

    java.math.BigDecimal getTotalAmount();

    /** Tiền hoàn của package (sheet refund file xưởng); null = không có dòng refund. */
    java.math.BigDecimal getRefundTotalAmount();
  }
}
