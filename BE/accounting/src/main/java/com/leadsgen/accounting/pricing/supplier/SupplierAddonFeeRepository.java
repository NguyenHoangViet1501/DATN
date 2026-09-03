package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierAddonFee;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Phí dịch vụ thêm giá trả sup. Khoá 1 bản active / (variant, addon_type, window). */
public interface SupplierAddonFeeRepository extends JpaRepository<SupplierAddonFee, Long> {

  @Modifying
  @Transactional
  @Query(
      "update SupplierAddonFee a set a.active = false"
          + " where a.variantId = :variantId and a.applyFrom = :applyFrom and a.active = true")
  int deactivateActive(String variantId, LocalDateTime applyFrom);

  /** Thu hồi 1 lần import: tắt active toàn bộ phí dịch vụ của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierAddonFee a set a.active = false"
          + " where a.batchId = :batchId and a.active = true")
  int deactivateByBatchId(UUID batchId);

  Optional<SupplierAddonFee> findByVariantIdAndAddonTypeAndApplyFrom(
      String variantId, String addonType, LocalDateTime applyFrom);

  List<SupplierAddonFee> findByVariantIdIn(Collection<String> variantIds);

  /** Mọi dịch vụ thêm đang có (bộ cột hiển thị). */
  @Query("select distinct a.addonType from SupplierAddonFee a")
  List<String> findDistinctAddonTypes();
}
