package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface VariantTierPriceRepository extends JpaRepository<VariantTierPrice, Long> {

  /** Xoá toàn bộ giá tier theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá tier prices theo danh sách variantId. */
  @Transactional
  void deleteByVariantIdIn(Collection<String> variantIds);

  /** Upsert import: 1 dòng theo (variant, tier, nguồn giá). */
  Optional<VariantTierPrice> findByVariantIdAndTierCodeAndPriceSource(
      String variantId, TierCode tierCode, PriceSource priceSource);

  /** Batch CẢ HAI nguồn (đối soát tự lọc precedence PROMOTION→FACTORY). */
  List<VariantTierPrice> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantTierPrice> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);
}
