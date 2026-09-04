package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipWeightPrice;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Giá ship trả sup theo bậc cân. Khoá 1 bản active / (xưởng, nước, nhóm SP, bậc, đợt). */
public interface SupplierShipWeightPriceRepository
    extends JpaRepository<SupplierShipWeightPrice, Long> {

  /** Các xưởng đang có giá ship theo cân — FE dùng để dựng dropdown chọn xưởng. */
  @Query(
      "select distinct p.workshopKey from SupplierShipWeightPrice p"
          + " where p.active = true order by p.workshopKey")
  List<String> findWorkshopKeys();

  /** Cửa sổ (đợt) của 1 xưởng — chọn đợt theo ngày xem. */
  @Query(
      "select distinct p.applyFrom as applyFrom, p.applyTo as applyTo"
          + " from SupplierShipWeightPrice p"
          + " where p.workshopKey = :workshopKey and p.active = true")
  List<PriceWindowProjection> findWindows(String workshopKey);

  /** Một đợt giá: mốc bắt đầu (khoá đợt) + hạn cuối (null = không hạn). */
  interface PriceWindowProjection {
    LocalDateTime getApplyFrom();

    LocalDateTime getApplyTo();
  }

  List<SupplierShipWeightPrice> findByWorkshopKeyAndApplyFrom(
      String workshopKey, LocalDateTime applyFrom);

  /** Re-import cùng đợt: tắt bản cũ CỦA ĐÚNG ĐỢT ĐÓ, các đợt khác giữ nguyên. */
  @Modifying
  @Transactional
  @Query(
      "update SupplierShipWeightPrice p set p.active = false"
          + " where p.workshopKey = :workshopKey and p.applyFrom = :applyFrom and p.active = true")
  int deactivateWindow(String workshopKey, LocalDateTime applyFrom);

  /** Thu hồi 1 lần import (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierShipWeightPrice p set p.active = false"
          + " where p.batchId = :batchId and p.active = true")
  int deactivateByBatchId(UUID batchId);
}
