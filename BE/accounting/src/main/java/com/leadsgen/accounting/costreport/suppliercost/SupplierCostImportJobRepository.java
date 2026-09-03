package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Lịch sử các lần đối soát giá vốn tự tính (phân trang, lọc ngày tạo + tên file). */
public interface SupplierCostImportJobRepository
    extends JpaRepository<SupplierCostImportJob, UUID> {

  /**
   * Lịch sử theo khoảng ngày tạo + tên file + trạng thái hoàn thành.
   *
   * @param completed null = lấy CẢ hai tab
   */
  @Query(
      "select j from SupplierCostImportJob j"
          + " where j.deleted = false"
          + " and j.createdAt >= :from and j.createdAt < :toExclusive"
          + " and (:completed is null or j.completed = :completed)"
          + " and (:sourceFile is null"
          + " or lower(j.sourceFile) like lower(concat('%', :sourceFile, '%')))")
  Page<SupplierCostImportJob> search(
      @Param("from") Instant from,
      @Param("toExclusive") Instant toExclusive,
      @Param("completed") Boolean completed,
      @Param("sourceFile") String sourceFile,
      Pageable pageable);
}
