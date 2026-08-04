package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantPriceSheetRepository extends JpaRepository<VariantPriceSheet, Long> {

  /** Soft-delete: tắt active header đang hiệu lực của 1 variant theo nguồn (bulk, chạy ngay). */
  @Modifying
  @Transactional
  @Query(
      "update VariantPriceSheet s set s.active = false"
          + " where s.variantId = :variantId and s.priceSource = :source and s.active = true")
  int deactivateActive(String variantId, PriceSource source);

  /** Soft-delete theo WINDOW (giá xưởng): chỉ tắt header cùng {@code applyFrom}. */
  @Modifying
  @Transactional
  @Query(
      "update VariantPriceSheet s set s.active = false"
          + " where s.variantId = :variantId and s.priceSource = :source and s.active = true"
          + " and s.applyFrom = :applyFrom")
  int deactivateActive(String variantId, PriceSource source, java.time.LocalDateTime applyFrom);

  /** Thu hồi 1 lần import: tắt active toàn bộ header FACTORY của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantPriceSheet s set s.active = false"
          + " where s.batchId = :batchId and s.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.FACTORY and s.active = true")
  int deactivateByBatchId(java.util.UUID batchId);

  /** Thu hồi KM: tắt active header PROMOTION của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantPriceSheet s set s.active = false"
          + " where s.batchId = :batchId and s.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.PROMOTION and s.active = true")
  int deactivatePromotionByBatchId(java.util.UUID batchId);

  /** Khôi phục KM lần trước: bật lại active header PROMOTION của batch. NATIVE để bypass
   * {@code @SQLRestriction("active = 1")}; batch_id BINARY(16) → UNHEX(REPLACE(uuid,'-','')). */
  @Modifying
  @Transactional
  @Query(
      value =
          "UPDATE variant_price_sheets SET active = 1"
              + " WHERE batch_id = UNHEX(REPLACE(:batchId, '-', ''))"
              + " AND price_source = 'PROMOTION' AND active = 0",
      nativeQuery = true)
  int reactivatePromotionByBatchId(String batchId);

  /** Soft-delete toàn bộ header 1 nguồn (full-replace khi import KM). */
  @Modifying
  @Transactional
  @Query(
      "update VariantPriceSheet s set s.active = false where s.priceSource = :source and s.active = true")
  int deactivateActiveBySource(PriceSource source);

  /** Variant có giá (header 1-1) chưa? Dùng để chọn variant giữ lại khi gộp bản trùng logic. */
  boolean existsByVariantId(String variantId);

  /** Upsert import: header theo (variant, nguồn giá). */
  Optional<VariantPriceSheet> findByVariantIdAndPriceSource(
      String variantId, PriceSource priceSource);

  /** Upsert theo WINDOW (giá xưởng): header active theo (variant, nguồn, apply_from). */
  Optional<VariantPriceSheet> findByVariantIdAndPriceSourceAndApplyFrom(
      String variantId, PriceSource priceSource, java.time.LocalDateTime applyFrom);

  /**
   * Batch header theo nguồn cho 1 tập variant — đọc date_version sẵn có (dedup theo ngày khi
   * import).
   */
  List<VariantPriceSheet> findByVariantIdInAndPriceSource(
      java.util.Collection<String> variantIds, PriceSource priceSource);

  /** Shortcode (distinct) có giá theo nguồn — lọc product cho tab KM. */
  @Query(
      "select distinct s.productShortcode from VariantPriceSheet s where s.priceSource = :source")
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

  /** Xoá HẲN price sheets theo variantId (cả active lẫn lịch sử) — khi variant bị xoá vĩnh viễn. */
  @Modifying
  @Transactional
  @Query("delete from VariantPriceSheet s where s.variantId in :variantIds")
  void deleteByVariantIdIn(java.util.Collection<String> variantIds);
}
