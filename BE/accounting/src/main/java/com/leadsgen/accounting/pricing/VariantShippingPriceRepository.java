package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantShippingPriceRepository extends JpaRepository<VariantShippingPrice, Long> {

  /** Xoá toàn bộ giá ship theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá shipping prices theo danh sách variantId. */
  @Transactional
  void deleteByVariantIdIn(Collection<String> variantIds);

  /** Upsert import: 1 dòng theo (variant, method, zone, nguồn giá). */
  Optional<VariantShippingPrice> findByVariantIdAndMethodAndZoneAndPriceSource(
      String variantId, ShippingMethod method, String zone, PriceSource priceSource);

  /** Batch CẢ HAI nguồn (đối soát). */
  List<VariantShippingPrice> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantShippingPrice> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);

  /** Tất cả (method, zone) có trong DB (cho bộ cột shipping cố định toàn cục). */
  @Query("select distinct s.method as method, s.zone as zone from VariantShippingPrice s")
  List<MethodZoneView> findDistinctMethodZones();
}
