package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface VariantSideFeeRepository extends JpaRepository<VariantSideFee, Long> {

  /** Xoá toàn bộ phí mặt theo nguồn (full-replace khi import KM). */
  @Transactional
  void deleteByPriceSource(PriceSource priceSource);

  /** Xoá side fees theo danh sách variantId. */
  @Transactional
  void deleteByVariantIdIn(Collection<String> variantIds);

  /** Upsert import: 1 dòng theo (variant, loại phí, nguồn giá). */
  Optional<VariantSideFee> findByVariantIdAndFeeTypeAndPriceSource(
      String variantId, String feeType, PriceSource priceSource);

  /** Batch CẢ HAI nguồn (đối soát). */
  List<VariantSideFee> findByVariantIdIn(Collection<String> variantIds);

  /** Batch theo 1 nguồn (catalog FACTORY) — tránh N+1. */
  List<VariantSideFee> findByVariantIdInAndPriceSource(
      Collection<String> variantIds, PriceSource priceSource);

  /** Tất cả loại phí mặt thêm có trong DB (cho bộ cột cố định toàn cục). */
  @Query("select distinct s.feeType from VariantSideFee s")
  List<String> findDistinctFeeTypes();
}
