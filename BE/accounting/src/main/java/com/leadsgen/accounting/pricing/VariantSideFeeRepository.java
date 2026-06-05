package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VariantSideFeeRepository extends JpaRepository<VariantSideFee, Long> {

  Optional<VariantSideFee> findByVariantIdAndFeeType(String variantId, String feeType);

  /** Batch theo tập variant (trang catalog) — tránh N+1. */
  List<VariantSideFee> findByVariantIdIn(Collection<String> variantIds);

  /** Tất cả loại phí mặt thêm có trong DB (cho bộ cột cố định toàn cục). */
  @Query("select distinct s.feeType from VariantSideFee s")
  List<String> findDistinctFeeTypes();
}
