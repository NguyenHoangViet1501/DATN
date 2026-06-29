package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantAddonFeeRepository extends JpaRepository<VariantAddonFee, Long> {

  /** Soft-delete: tắt active mọi bản đang hiệu lực của 1 variant theo nguồn (bulk, chạy ngay). */
  @Modifying
  @Transactional
  @Query(
      "update VariantAddonFee a set a.active = false"
          + " where a.variantId = :variantId and a.priceSource = :source and a.active = true")
  int deactivateActive(String variantId, PriceSource source);

  /** Soft-delete toàn bộ 1 nguồn (full-replace khi import KM). */
  @Modifying
  @Transactional
  @Query(
      "update VariantAddonFee a set a.active = false where a.priceSource = :source and a.active = true")
  int deactivateActiveBySource(PriceSource source);

  /** Xoá toàn bộ phí addon theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá HẲN addon fees theo variantId (cả active lẫn lịch sử) — khi variant bị xoá vĩnh viễn. */
  @Modifying
  @Transactional
  @Query("delete from VariantAddonFee a where a.variantId in :variantIds")
  void deleteByVariantIdIn(Collection<String> variantIds);

  /** Upsert import: 1 dòng theo (variant, addon, nguồn giá). */
  Optional<VariantAddonFee> findByVariantIdAndAddonTypeAndPriceSource(
      String variantId, AddonType addonType, PriceSource priceSource);

  /** Batch CẢ HAI nguồn (đối soát). */
  List<VariantAddonFee> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantAddonFee> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);

  /** Tất cả loại addon có trong DB (cho bộ cột cố định toàn cục). */
  @Query("select distinct a.addonType from VariantAddonFee a")
  List<AddonType> findDistinctAddonTypes();
}
