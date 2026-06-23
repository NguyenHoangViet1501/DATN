package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantTierPriceRepository extends JpaRepository<VariantTierPrice, Long> {

  /**
   * Soft-delete: tắt active bản tier đang hiệu lực của 1 variant theo nguồn (bulk, chạy ngay). CHỪA
   * TIER_6: bậc này nạp từ FILE RIÊNG (Tier6Import), KHÔNG có trong file giá xưởng/CTKM chính → nếu
   * tắt theo sẽ mất giá tier-6 sau mỗi lần import giá thường (đối soát/catalog đều mất base).
   */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false"
          + " where t.variantId = :variantId and t.priceSource = :source and t.active = true"
          + " and t.tierCode <> com.leadsgen.accounting.pricing.domain.TierCode.TIER_6")
  int deactivateActive(String variantId, PriceSource source);

  /** Soft-delete toàn bộ 1 nguồn (full-replace khi import KM). */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false where t.priceSource = :source and t.active = true")
  int deactivateActiveBySource(PriceSource source);

  /** Xoá toàn bộ giá tier theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá HẲN tier prices theo variantId (cả active lẫn lịch sử) — khi variant bị xoá vĩnh viễn. */
  @Modifying
  @Transactional
  @Query("delete from VariantTierPrice t where t.variantId in :variantIds")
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
