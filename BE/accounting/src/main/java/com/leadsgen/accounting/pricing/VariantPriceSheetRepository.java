package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantPriceSheetRepository extends JpaRepository<VariantPriceSheet, Long> {

  Optional<VariantPriceSheet> findByVariantId(String variantId);
}
