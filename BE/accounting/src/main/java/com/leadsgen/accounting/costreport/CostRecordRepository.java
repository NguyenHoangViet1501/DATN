package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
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
   * trạng thái đối soát, và khoảng payment_date [from, to). Tham số null → bỏ qua điều kiện đó.
   */
  @Query(
      "select r from CostRecord r where r.importJobId = :jobId"
          + " and (:orderId is null or lower(r.orderId) like lower(concat('%', :orderId, '%')))"
          + " and (:packageId is null or lower(r.packageId) like lower(concat('%', :packageId, '%')))"
          + " and (:status is null or r.reconStatus = :status)"
          + " and (:invoiceNo is null or r.invoiceNo = :invoiceNo)"
          + " and (:from is null or r.paymentDate >= :from)"
          + " and (:to is null or r.paymentDate < :to)"
          + " order by r.orderId asc, r.packageId asc, r.burgerSku asc, r.supSku asc")
  Page<CostRecord> findByImportJobId(
      @Param("jobId") UUID jobId,
      @Param("orderId") String orderId,
      @Param("packageId") String packageId,
      @Param("status") ReconStatus status,
      @Param("invoiceNo") String invoiceNo,
      @Param("from") LocalDateTime from,
      @Param("to") LocalDateTime to,
      Pageable pageable);

  /** Danh sách invoice_no distinct (không rỗng) của 1 job — nguồn cho dropdown lọc hóa đơn. */
  @Query(
      "select distinct r.invoiceNo from CostRecord r"
          + " where r.importJobId = :jobId and r.invoiceNo is not null and r.invoiceNo <> ''"
          + " order by r.invoiceNo asc")
  List<String> findDistinctInvoiceNos(@Param("jobId") UUID jobId);
}
