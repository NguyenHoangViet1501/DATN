package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CostImportJobRepository extends JpaRepository<CostImportJob, UUID> {

  /** List job theo khoảng [from, toExclusive) trên created_at. */
  Page<CostImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  /** List job theo trạng thái hoàn thành + khoảng [from, toExclusive) trên created_at. */
  Page<CostImportJob> findByCompletedAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      boolean completed, Instant from, Instant toExclusive, Pageable pageable);
}
