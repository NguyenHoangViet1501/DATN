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

  /**
   * Soft-delete theo WINDOW (giá xưởng): chỉ tắt bản cùng {@code applyFrom} → re-import 1 window
   * không đụng các window khác. CHỪA TIER_6 (base, nạp riêng, không theo window).
   */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false"
          + " where t.variantId = :variantId and t.priceSource = :source and t.active = true"
          + " and t.applyFrom = :applyFrom"
          + " and t.tierCode <> com.leadsgen.accounting.pricing.domain.TierCode.TIER_6")
  int deactivateActive(String variantId, PriceSource source, java.time.LocalDateTime applyFrom);

  /** Soft-delete toàn bộ 1 nguồn (full-replace khi import KM). */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false where t.priceSource = :source and t.active = true")
  int deactivateActiveBySource(PriceSource source);

  /** Thu hồi 1 lần import: tắt active toàn bộ tier FACTORY của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false"
          + " where t.batchId = :batchId and t.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.FACTORY and t.active = true")
  int deactivateByBatchId(java.util.UUID batchId);

  /** Thu hồi KM: tắt active tier price PROMOTION của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantTierPrice t set t.active = false"
          + " where t.batchId = :batchId and t.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.PROMOTION and t.active = true")
  int deactivatePromotionByBatchId(java.util.UUID batchId);

  /**
   * Khôi phục KM lần trước: bật lại active tier price PROMOTION của batch. NATIVE để bypass
   * {@code @SQLRestriction("active = 1")} (JPQL sẽ bị nối AND active=1 → không khớp dòng active=0).
   * batch_id là BINARY(16) → dùng UNHEX(REPLACE(uuid,'-','')) để so khớp bytes JPA lưu.
   */
  @Modifying
  @Transactional
  @Query(
      value =
          "UPDATE variant_tier_prices SET active = 1"
              + " WHERE batch_id = UNHEX(REPLACE(:batchId, '-', ''))"
              + " AND price_source = 'PROMOTION' AND active = 0",
      nativeQuery = true)
  int reactivatePromotionByBatchId(String batchId);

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

  /** Upsert theo WINDOW (giá xưởng): 1 dòng active theo (variant, tier, nguồn, apply_from). */
  Optional<VariantTierPrice> findByVariantIdAndTierCodeAndPriceSourceAndApplyFrom(
      String variantId,
      TierCode tierCode,
      PriceSource priceSource,
      java.time.LocalDateTime applyFrom);

  /** Batch CẢ HAI nguồn (đối soát tự lọc precedence PROMOTION→FACTORY). */
  List<VariantTierPrice> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantTierPrice> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);
}
