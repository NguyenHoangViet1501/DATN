package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZone;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantShippingPriceRepository extends JpaRepository<VariantShippingPrice, Long> {

  Optional<VariantShippingPrice> findByVariantIdAndMethodAndZone(
      String variantId, ShippingMethod method, ShippingZone zone);
}
