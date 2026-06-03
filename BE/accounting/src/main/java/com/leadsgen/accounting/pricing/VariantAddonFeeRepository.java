package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantAddonFeeRepository extends JpaRepository<VariantAddonFee, Long> {

  Optional<VariantAddonFee> findByVariantIdAndAddonType(String variantId, AddonType addonType);
}
