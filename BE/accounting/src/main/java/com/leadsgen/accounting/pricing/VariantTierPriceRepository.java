package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantTierPriceRepository extends JpaRepository<VariantTierPrice, Long> {

  Optional<VariantTierPrice> findByVariantIdAndTierCode(String variantId, TierCode tierCode);

  /** Batch theo tập variant (trang catalog) — tránh N+1. */
  List<VariantTierPrice> findByVariantIdIn(Collection<String> variantIds);
}
