package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantTierPriceRepository extends JpaRepository<VariantTierPrice, Long> {

  Optional<VariantTierPrice> findByVariantIdAndTierCode(String variantId, TierCode tierCode);
}
