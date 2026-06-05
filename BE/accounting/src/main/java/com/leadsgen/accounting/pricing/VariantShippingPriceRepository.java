package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VariantShippingPriceRepository extends JpaRepository<VariantShippingPrice, Long> {

  Optional<VariantShippingPrice> findByVariantIdAndMethodAndZone(
      String variantId, ShippingMethod method, String zone);

  /** Batch theo tập variant (trang catalog) — tránh N+1. */
  List<VariantShippingPrice> findByVariantIdIn(Collection<String> variantIds);

  /** Tất cả (method, zone) có trong DB (cho bộ cột shipping cố định toàn cục). */
  @Query("select distinct s.method as method, s.zone as zone from VariantShippingPrice s")
  List<MethodZoneView> findDistinctMethodZones();
}
