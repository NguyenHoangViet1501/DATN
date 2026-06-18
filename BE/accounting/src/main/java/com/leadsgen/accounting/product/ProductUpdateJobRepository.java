package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductUpdateJobRepository extends JpaRepository<ProductUpdateJob, UUID> {

  /** List job theo khoảng [from, toExclusive) trên created_at. */
  Page<ProductUpdateJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);
}
