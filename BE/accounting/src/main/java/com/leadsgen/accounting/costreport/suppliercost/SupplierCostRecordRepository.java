package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import jakarta.persistence.QueryHint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Dòng đối soát giá vốn tự tính của 1 job. */
public interface SupplierCostRecordRepository extends JpaRepository<SupplierCostRecord, Long> {

  /** Bộ lọc bảng chi tiết: order / package / trạng thái / invoice / khoảng payment_date. */
  @Query(
      "select r from SupplierCostRecord r where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)")
  Page<SupplierCostRecord> search(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners,
      Pageable pageable);

  /**
   * Số liệu đã gom THEO PACKAGE cho hàng TỔNG (service cộng các package lại). Cột {@code self*}
   * cộng theo DÒNG; cột package lặp trên mọi dòng nên lấy {@code max} là đủ.
   */
  @Query(
      "select r.packageId as packageId,"
          + " sum(r.selfBase) as selfBase, sum(r.selfShip) as selfShip,"
          + " sum(r.selfLabel) as selfLabel, sum(r.selfTax) as selfTax,"
          + " max(r.pkgSelfBase) as pkgSelfBase, max(r.pkgSelfShip) as pkgSelfShip,"
          + " max(r.pkgSelfLabel) as pkgSelfLabel, max(r.pkgSelfTax) as pkgSelfTax,"
          + " max(r.pkgSelfTotal) as pkgSelfTotal,"
          + " max(r.baseCost) as baseCost, max(r.shippingFee) as shippingFee,"
          + " max(r.labelFee) as labelFee, max(r.taxCost) as taxCost,"
          + " max(r.totalAmount) as totalAmount,"
          + " max(r.baseDiff) as baseDiff, max(r.shipDiff) as shipDiff,"
          + " max(r.labelDiff) as labelDiff, max(r.taxDiff) as taxDiff,"
          + " max(r.totalDiff) as totalDiff"
          + " from SupplierCostRecord r where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)"
          + " group by r.packageId")
  List<PackageTotals> findPackageTotals(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners);

  /**
   * Các giá trị "Chênh lệch tổng" có trong lần đối soát (đã làm tròn 2 chữ số như bảng hiển thị) để
   * dựng dropdown lọc của cột. Áp ĐÚNG các bộ lọc khác — kể cả 3 cột lọc còn lại (Ghi chú, Payment
   * date, Partner) — nhưng KHÔNG áp chính bộ lọc chênh lệch, để người dùng vẫn bỏ tick/chọn lại
   * được (lọc chéo kiểu Excel). Bỏ 3 cột kia ra thì dropdown liệt kê cả giá trị của xưởng/ngày đã
   * bị lọc mất, tick vào là ra bảng rỗng.
   *
   * <p>Dòng chưa có thông tin xưởng ({@code total_diff} null) KHÔNG có trong danh sách: đã chọn giá
   * trị cụ thể thì dòng không có giá trị nào không khớp.
   */
  @Query(
      "select distinct round(r.totalDiff, 2) from SupplierCostRecord r"
          + " where r.importJobId = :jobId and r.totalDiff is not null"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)"
          + " order by round(r.totalDiff, 2)")
  List<BigDecimal> findDistinctTotalDiffs(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners);

  /**
   * Các giá trị "Ghi chú" có trong lần đối soát để dựng dropdown lọc của cột. Dòng chưa có ghi chú
   * trả về nhãn "Chưa có ghi chú" (KHÔNG phải chuỗi rỗng): giá trị rỗng đứng một mình trên query
   * string bị Spring hiểu là "không lọc" nên tick riêng ô đó sẽ ra CẢ BẢNG — đúng lỗi "lọc ghi chú
   * rỗng mà vẫn dính refund". Có nhãn thật thì lọc chạy đúng.
   *
   * <p>So sánh sau khi {@code trim} nên ghi chú chỉ gồm khoảng trắng cũng vào nhóm "chưa có".
   *
   * <p>Áp ĐÚNG các bộ lọc khác nhưng KHÔNG áp chính bộ lọc ghi chú — người dùng vẫn thấy đủ lựa
   * chọn để bỏ tick/chọn lại (lọc chéo kiểu Excel).
   */
  @Query(
      "select distinct coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') from SupplierCostRecord r"
          + " where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)"
          + " order by coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú')")
  List<String> findDistinctNotes(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners);

  /** Số liệu 1 package (đã gom) — service cộng dồn thành hàng TỔNG. */
  /**
   * Các NGÀY thanh toán có trong lần đối soát để dựng dropdown lọc của cột payment date.
   *
   * <p>Áp ĐÚNG các bộ lọc khác nhưng KHÔNG áp chính bộ lọc ngày — người dùng vẫn thấy đủ lựa chọn
   * để bỏ tick/chọn lại (lọc chéo kiểu Excel), giống cách 2 cột lọc kia đang làm.
   *
   * <p>Trả về PROJECTION chứ không phải {@code List<LocalDate>} thẳng: {@code cast(... as date)}
   * cho ra {@code java.sql.Date}, mà Spring Data không tự đổi sang {@code LocalDate} cho kết quả vô
   * hướng (chỉ làm được qua getter của projection) — trả thẳng sẽ lỗi ConverterNotFound.
   */
  @Query(
      "select distinct cast(r.paymentDate as date) as day from SupplierCostRecord r"
          + " where r.importJobId = :jobId and r.paymentDate is not null"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)"
          + " order by cast(r.paymentDate as date)")
  List<PaymentDayRow> findDistinctPaymentDates(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners);

  interface PackageTotals {
    BigDecimal getSelfBase();

    BigDecimal getSelfShip();

    BigDecimal getSelfLabel();

    BigDecimal getSelfTax();

    BigDecimal getPkgSelfBase();

    BigDecimal getPkgSelfShip();

    BigDecimal getPkgSelfLabel();

    BigDecimal getPkgSelfTax();

    BigDecimal getPkgSelfTotal();

    BigDecimal getBaseCost();

    BigDecimal getShippingFee();

    BigDecimal getLabelFee();

    BigDecimal getTaxCost();

    BigDecimal getTotalAmount();

    BigDecimal getBaseDiff();

    BigDecimal getShipDiff();

    BigDecimal getLabelDiff();

    BigDecimal getTaxDiff();

    BigDecimal getTotalDiff();
  }

  /**
   * Dấu hiệu tiền hoàn của 1 package — nguồn để suy lại nhãn "refund" / "đã trả và refund" mỗi lần
   * kế toán lưu ghi chú.
   *
   * <p>Query gộp nên KHÔNG bao giờ rỗng: package không tồn tại thì trả 1 dòng toàn null → nơi gọi
   * hiểu là "không có tiền hoàn". Giá trị lặp trên mọi dòng của package nên {@code max} là giá trị
   * đó.
   */
  @Query(
      "select max(r.refundTotalAmount) as refundTotalAmount,"
          + " max(case when r.paidAndRefunded = true then 1 else 0 end) as paidAndRefunded"
          + " from SupplierCostRecord r"
          + " where r.importJobId = :jobId and r.orderId = :orderId"
          + "   and r.packageId = :packageId")
  RefundFlags findRefundFlags(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId);

  /** Cả hai trường null/0 = package phải trả bình thường (không có nhãn hệ thống). */
  interface RefundFlags {
    BigDecimal getRefundTotalAmount();

    Integer getPaidAndRefunded();
  }

  /**
   * Số XƯỞNG của từng package kèm hoá đơn + dấu hiệu tiền hoàn — nguồn cho tab "Tổng hợp invoice".
   * Gom theo (order, package) NGAY Ở DB: số xưởng lặp trên mọi dòng của package nên phải {@code
   * max} trước, không thì package nhiều line-item bị cộng trùng bấy nhiêu lần.
   *
   * <p>Loại đơn (phải trả / hoàn / đã trả và hoàn) suy từ {@code refundTotalAmount} + {@code
   * paidAndRefunded}, KHÔNG đọc ghi chú — ghi chú là ô kế toán sửa được. Cùng quy ước với {@code
   * CostRecordRepository#findInvoicePackages} của luồng Import report.
   *
   * <p>{@code paidAndRefunded} phải bọc {@code case when} vì HQL không cho {@code max()} trên kiểu
   * boolean; giá trị lặp trên mọi dòng của package nên {@code max} chính là cờ đó.
   */
  @QueryHints(@QueryHint(name = "jakarta.persistence.query.timeout", value = "8000"))
  @Query(
      "select min(r.invoiceNo) as invoiceNo,"
          + " sum(r.qty) as quantity, max(r.baseCost) as baseCost,"
          + " max(r.shippingFee) as shippingFee, max(r.labelFee) as labelFee,"
          + " max(r.taxCost) as taxCost, max(r.totalAmount) as totalAmount,"
          + " max(r.refundTotalAmount) as refundTotalAmount,"
          + " max(case when r.paidAndRefunded = true then 1 else 0 end) as paidAndRefunded"
          + " from SupplierCostRecord r"
          + " where r.importJobId = :jobId"
          + " group by r.orderId, r.packageId")
  List<InvoicePackageProjection> findInvoicePackages(@Param("jobId") UUID jobId);

  /** Số xưởng của 1 package kèm hoá đơn + dấu hiệu tiền hoàn — service gom theo hoá đơn. */
  interface InvoicePackageProjection {
    /** null/rỗng = package chưa có số hoá đơn. */
    String getInvoiceNo();

    /** Tổng số lượng của các line-item trong package. */
    Long getQuantity();

    BigDecimal getBaseCost();

    BigDecimal getShippingFee();

    BigDecimal getLabelFee();

    BigDecimal getTaxCost();

    BigDecimal getTotalAmount();

    /** Tiền HOÀN của package; {@code null} = package không có dòng ở sheet refund. */
    BigDecimal getRefundTotalAmount();

    /** 1 = package có ở CẢ sheet invoice và sheet refund ("đã trả và refund"); 0 = không. */
    Integer getPaidAndRefunded();
  }

  /**
   * Các XƯỞNG có trong lần đối soát để dựng dropdown lọc của cột Partner. Áp cùng bộ lọc nền như
   * danh sách ngày ở trên và KHÔNG áp chính bộ lọc xưởng (lọc chéo kiểu Excel).
   *
   * <p>Dòng chưa xác định được xưởng trả về nhãn "Chưa rõ xưởng" (KHÔNG phải chuỗi rỗng): giá trị
   * rỗng đứng một mình trên query string bị Spring hiểu là "không lọc" nên tick riêng ô đó sẽ ra cả
   * bảng. Có nhãn thật thì lọc chạy đúng và dropdown cũng dễ đọc hơn.
   */
  @Query(
      "select distinct coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') from SupplierCostRecord r"
          + " where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " and (:diffOff = true or round(r.totalDiff, 2) in :totalDiffs)"
          + " and (:noteOff = true or coalesce(nullif(trim(r.note), ''), 'Chưa có ghi chú') in :notes)"
          + " and (:pdOff = true or cast(r.paymentDate as date) in :paymentDates)"
          + " and (:partnerOff = true or coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng') in :partners)"
          + " order by coalesce(nullif(trim(r.partner), ''), 'Chưa rõ xưởng')")
  List<String> findDistinctPartners(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") SupplierReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      @Param("diffOff") boolean diffOff,
      @Param("totalDiffs") List<BigDecimal> totalDiffs,
      @Param("noteOff") boolean noteOff,
      @Param("notes") List<String> notes,
      @Param("pdOff") boolean pdOff,
      @Param("paymentDates") List<LocalDate> paymentDates,
      @Param("partnerOff") boolean partnerOff,
      @Param("partners") List<String> partners);

  /** Một NGÀY thanh toán có trong job (mức ngày, đã bỏ giờ). */
  interface PaymentDayRow {
    LocalDate getDay();
  }

  /** Invoice no. có trong job — nguồn cho dropdown lọc hoá đơn. */
  @Query(
      "select distinct r.invoiceNo from SupplierCostRecord r"
          + " where r.importJobId = :jobId and r.invoiceNo is not null and r.invoiceNo <> ''"
          + " order by r.invoiceNo")
  List<String> findInvoiceNos(@Param("jobId") UUID jobId);

  /**
   * Dòng của một số package trong 1 job — cho "đối soát lại theo bảng giá ngày …". Lấy TRỌN dòng
   * của package (kể cả dòng người dùng không tích) vì ship/label tính theo shipment.
   */
  List<SupplierCostRecord> findByImportJobIdAndPackageIdIn(
      UUID importJobId, Collection<String> packageIds);

  /** Toàn bộ dòng của job — dùng khi áp file xưởng rồi tính lại tổng theo package. */
  List<SupplierCostRecord> findByImportJobIdOrderByPackageIdAscIdAsc(UUID importJobId);

  /** Số package (khác nhau) của job theo trạng thái đối soát — cho thống kê ở job. */
  @Query(
      "select r.reconStatus, count(distinct r.packageId) from SupplierCostRecord r"
          + " where r.importJobId = :jobId group by r.reconStatus")
  List<Object[]> countPackagesByStatus(UUID jobId);

  /**
   * Ghi chú lưu theo PACKAGE nên cập nhật cho MỌI dòng của package cùng lúc (giá trị lặp như các
   * cột package khác).
   */
  @Modifying
  @Transactional
  @Query(
      "update SupplierCostRecord r set r.note = :note"
          + " where r.importJobId = :jobId and r.orderId = :orderId and r.packageId = :packageId")
  int updateNote(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("note") String note);

  /** Xoá dữ liệu của 1 job (chạy lại từ đầu) — job là đơn vị chạy, không cần giữ dòng cũ. */
  @Modifying
  @Transactional
  @Query("delete from SupplierCostRecord r where r.importJobId = :jobId")
  int deleteByImportJobId(UUID jobId);
}
