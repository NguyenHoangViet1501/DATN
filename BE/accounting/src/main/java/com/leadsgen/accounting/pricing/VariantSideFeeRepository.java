package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantSideFeeRepository extends JpaRepository<VariantSideFee, Long> {

  Optional<VariantSideFee> findByVariantIdAndFeeType(String variantId, String feeType);
}
