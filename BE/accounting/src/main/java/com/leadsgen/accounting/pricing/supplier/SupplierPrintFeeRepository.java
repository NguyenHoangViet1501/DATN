package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierPrintFee;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Phí mặt in giá trả sup. Khoá 1 bản active / (variant, fee_type, window). */
public interface SupplierPrintFeeRepository extends JpaRepository<SupplierPrintFee, Long> {

  @Modifying
  @Transactional
  @Query(
      "update SupplierPrintFee f set f.active = false"
          + " where f.variantId = :variantId and f.applyFrom = :applyFrom and f.active = true")
  int deactivateActive(String variantId, LocalDateTime applyFrom);

  /** Thu hồi 1 lần import: tắt active toàn bộ phí mặt in của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierPrintFee f set f.active = false"
          + " where f.batchId = :batchId and f.active = true")
  int deactivateByBatchId(UUID batchId);

  Optional<SupplierPrintFee> findByVariantIdAndFeeTypeAndApplyFrom(
      String variantId, String feeType, LocalDateTime applyFrom);

  List<SupplierPrintFee> findByVariantIdIn(Collection<String> variantIds);

  /** Mọi loại phí mặt in đang có (bộ cột hiển thị). */
  @Query("select distinct f.feeType from SupplierPrintFee f")
  List<String> findDistinctFeeTypes();
}
