package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceImportJobRepository extends JpaRepository<PriceImportJob, UUID> {

  /** List job theo khoảng [from, toExclusive) trên created_at (dùng idx_job_created_at). */
  Page<PriceImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  /** Như trên + lọc theo TÊN FILE đã import (chứa chuỗi, không phân biệt hoa thường). */
  Page<PriceImportJob>
      findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
          Instant from, Instant toExclusive, String sourceFile, Pageable pageable);

  /**
   * Batch giá LIỀN TRƯỚC theo nguồn: job cùng {@code priceSource}, đã SUCCEEDED, CHƯA thu hồi, tạo
   * trước {@code createdAt} — mới nhất trước đó. Dùng khi thu hồi KM để khôi phục bảng KM lần trước.
   */
  Optional<PriceImportJob>
      findFirstByPriceSourceAndStatusAndRevokedAtIsNullAndCreatedAtLessThanOrderByCreatedAtDesc(
          PriceSource priceSource, PriceImportStatus status, Instant createdAt);
}
