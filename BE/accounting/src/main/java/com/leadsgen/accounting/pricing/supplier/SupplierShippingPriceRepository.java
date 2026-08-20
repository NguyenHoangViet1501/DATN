package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierShippingPrice;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Giá ship trả sup. Khoá 1 bản active / (variant, method, zone, window). */
public interface SupplierShippingPriceRepository
    extends JpaRepository<SupplierShippingPrice, Long> {

  @Modifying
  @Transactional
  @Query(
      "update SupplierShippingPrice p set p.active = false"
          + " where p.variantId = :variantId and p.applyFrom = :applyFrom and p.active = true")
  int deactivateActive(String variantId, LocalDateTime applyFrom);

  /** Thu hồi 1 lần import: tắt active toàn bộ giá ship của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierShippingPrice p set p.active = false"
          + " where p.batchId = :batchId and p.active = true")
  int deactivateByBatchId(UUID batchId);

  Optional<SupplierShippingPrice> findByVariantIdAndMethodAndZoneAndApplyFrom(
      String variantId, ShippingMethod method, String zone, LocalDateTime applyFrom);

  List<SupplierShippingPrice> findByVariantIdIn(Collection<String> variantIds);
}
