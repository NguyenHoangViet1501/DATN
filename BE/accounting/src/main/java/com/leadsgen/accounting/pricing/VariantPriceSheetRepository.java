package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantPriceSheetRepository extends JpaRepository<VariantPriceSheet, Long> {

  /** Upsert import: header theo (variant, nguồn giá). */
  Optional<VariantPriceSheet> findByVariantIdAndPriceSource(
      String variantId, PriceSource priceSource);

  /** Shortcode (distinct) có giá theo nguồn — lọc product cho tab KM. */
  @Query("select distinct s.productShortcode from VariantPriceSheet s where s.priceSource = :source")
  List<String> findShortcodesByPriceSource(PriceSource source);

  /** variant_id có giá theo nguồn (trong tập cho trước) — lọc đến cấp variant cho tab KM. */
  @Query(
      "select s.variantId from VariantPriceSheet s"
          + " where s.priceSource = :source and s.variantId in :variantIds")
  List<String> findVariantIdsByPriceSourceAndVariantIdIn(
      PriceSource source, java.util.Collection<String> variantIds);

  /** Xoá toàn bộ header theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);
}
