package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CostImportJobRepository extends JpaRepository<CostImportJob, UUID> {

  /** List job CHƯA XOÁ theo khoảng [from, toExclusive) trên created_at. */
  Page<CostImportJob> findByDeletedFalseAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  /** List job CHƯA XOÁ theo trạng thái hoàn thành + khoảng [from, toExclusive) trên created_at. */
  Page<CostImportJob>
      findByDeletedFalseAndCompletedAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
          boolean completed, Instant from, Instant toExclusive, Pageable pageable);

  /**
   * Như trên nhưng tìm thêm theo TÊN report (khớp một phần, không phân biệt hoa/thường);
   * {@code name} null → không lọc theo tên.
   *
   * <p>Tên report lưu ở {@code source_file} — nút đổi tên ghi thẳng vào cột này, nên tìm được cả
   * tên file gốc lẫn tên đã đổi. Dùng {@code like '%...%'} nên không dùng được index; bảng job chỉ
   * cỡ trăm dòng (1 dòng/lượt import) nên chấp nhận full scan.
   *
   * <p>Job đã xoá mềm ({@code deleted = true}) bị loại khỏi mọi trang danh sách.
   */
  @Query(
      "select j from CostImportJob j where j.deleted = false and j.completed = :completed"
          + " and j.createdAt >= :from and j.createdAt < :toExclusive"
          + " and (:name is null or lower(j.sourceFile) like lower(concat('%', :name, '%')))")
  Page<CostImportJob> searchByName(
      @Param("completed") boolean completed,
      @Param("from") Instant from,
      @Param("toExclusive") Instant toExclusive,
      @Param("name") String name,
      Pageable pageable);
}
