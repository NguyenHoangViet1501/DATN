package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantSideFeeRepository extends JpaRepository<VariantSideFee, Long> {

  /** Soft-delete: tắt active mọi bản đang hiệu lực của 1 variant theo nguồn (bulk, chạy ngay). */
  @Modifying
  @Transactional
  @Query(
      "update VariantSideFee s set s.active = false"
          + " where s.variantId = :variantId and s.priceSource = :source and s.active = true")
  int deactivateActive(String variantId, PriceSource source);

  /** Soft-delete theo WINDOW (giá xưởng): chỉ tắt bản cùng {@code applyFrom}. */
  @Modifying
  @Transactional
  @Query(
      "update VariantSideFee s set s.active = false"
          + " where s.variantId = :variantId and s.priceSource = :source and s.active = true"
          + " and s.applyFrom = :applyFrom")
  int deactivateActive(String variantId, PriceSource source, java.time.LocalDateTime applyFrom);

  /** Soft-delete toàn bộ 1 nguồn (full-replace khi import KM). */
  @Modifying
  @Transactional
  @Query(
      "update VariantSideFee s set s.active = false where s.priceSource = :source and s.active = true")
  int deactivateActiveBySource(PriceSource source);

  /** Thu hồi 1 lần import: tắt active toàn bộ phí mặt FACTORY của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantSideFee s set s.active = false"
          + " where s.batchId = :batchId and s.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.FACTORY and s.active = true")
  int deactivateByBatchId(java.util.UUID batchId);

  /** Thu hồi KM: tắt active side fee PROMOTION của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update VariantSideFee s set s.active = false"
          + " where s.batchId = :batchId and s.priceSource ="
          + " com.leadsgen.accounting.pricing.domain.PriceSource.PROMOTION and s.active = true")
  int deactivatePromotionByBatchId(java.util.UUID batchId);

  /** Khôi phục KM lần trước: bật lại active side fee PROMOTION của batch. NATIVE để bypass
   * {@code @SQLRestriction("active = 1")}; batch_id BINARY(16) → UNHEX(REPLACE(uuid,'-','')). */
  @Modifying
  @Transactional
  @Query(
      value =
          "UPDATE variant_side_fees SET active = 1"
              + " WHERE batch_id = UNHEX(REPLACE(:batchId, '-', ''))"
              + " AND price_source = 'PROMOTION' AND active = 0",
      nativeQuery = true)
  int reactivatePromotionByBatchId(String batchId);

  /** Xoá toàn bộ phí mặt theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá HẲN side fees theo variantId (cả active lẫn lịch sử) — khi variant bị xoá vĩnh viễn. */
  @Modifying
  @Transactional
  @Query("delete from VariantSideFee s where s.variantId in :variantIds")
  void deleteByVariantIdIn(Collection<String> variantIds);

  /** Upsert import: 1 dòng theo (variant, loại phí, nguồn giá). */
  Optional<VariantSideFee> findByVariantIdAndFeeTypeAndPriceSource(
      String variantId, String feeType, PriceSource priceSource);

  /** Upsert theo WINDOW (giá xưởng): 1 dòng active theo (variant, loại phí, nguồn, apply_from). */
  Optional<VariantSideFee> findByVariantIdAndFeeTypeAndPriceSourceAndApplyFrom(
      String variantId, String feeType, PriceSource priceSource, java.time.LocalDateTime applyFrom);

  /** Batch CẢ HAI nguồn (đối soát). */
  List<VariantSideFee> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantSideFee> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);

  /** Tất cả loại phí mặt thêm có trong DB (cho bộ cột cố định toàn cục). */
  @Query("select distinct s.feeType from VariantSideFee s")
  List<String> findDistinctFeeTypes();
}
