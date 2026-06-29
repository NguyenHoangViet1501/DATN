package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceImportJobRepository extends JpaRepository<PriceImportJob, UUID> {

  /** List job theo khoảng [from, toExclusive) trên created_at (dùng idx_job_created_at). */
  Page<PriceImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);
}
