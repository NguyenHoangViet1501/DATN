package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleReportImportJobRepository extends JpaRepository<SaleReportImportJob, UUID> {

  /** List job theo khoảng [from, toExclusive) trên created_at. */
  Page<SaleReportImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  /** Như trên nhưng lọc thêm theo trạng thái hoàn thành (tab đã/chưa hoàn thành). */
  Page<SaleReportImportJob> findByCompletedAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      boolean completed, Instant from, Instant toExclusive, Pageable pageable);
}
