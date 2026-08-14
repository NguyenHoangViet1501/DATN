package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repository de truy cap thong tin thue nhap khau US/WW/EU theo variant va loai tinh.
 */
public interface VariantImportTaxRepository
    extends JpaRepository<VariantImportTax, Long> {

  /**
   * Tim cau hinh thue theo variant ID va loai tinh (bao gom ca ban ghi da xoa mem).
   *
   * <p>CHU Y: tu khi thue co cua so theo ngay, 1 (variant, calc_type) co the co NHIEU ban ghi —
   * dung {@link #findByVariantIdAndCalcTypeAndApplyFrom} khi can dung 1 cua so cu the.
   */
  List<VariantImportTax> findByVariantIdAndCalcType(String variantId, String calcType);

  /**
   * Tim ban ghi cua DUNG 1 cua so (variant + loai tinh + ngay bat dau) — khoa duy nhat moi.
   */
  Optional<VariantImportTax> findByVariantIdAndCalcTypeAndApplyFrom(
      String variantId, String calcType, LocalDateTime applyFrom);

  /**
   * Tim cac cua so thue dang hoat dong theo variant ID va loai tinh.
   */
  List<VariantImportTax> findByVariantIdAndCalcTypeAndDeletedFalse(
      String variantId, String calcType);

  /**
   * Tim danh sach thue dang hoat dong cho tap variant IDs va loai tinh.
   */
  List<VariantImportTax> findByVariantIdInAndCalcTypeAndDeletedFalse(
      Collection<String> variantIds, String calcType);

  /**
   * Tim tat ca cau hinh thue cho tap variant IDs va loai tinh.
   */
  List<VariantImportTax> findByVariantIdInAndCalcType(
      Collection<String> variantIds, String calcType);

  /**
   * Tat ca cau hinh thue dang hoat dong theo loai tinh (dung cho doi soat nap 1 lan/lo).
   */
  List<VariantImportTax> findByCalcTypeAndDeletedFalse(String calcType);

  /**
   * Tat ca cau hinh thue dang hoat dong (moi loai tinh/vung) — nap 1 lan cho doi soat, lay rate + calc
   * theo variant + vung (US/EU) tu chinh ban ghi.
   */
  List<VariantImportTax> findByDeletedFalse();

  /**
   * Thu hoi 1 lan import: xoa mem (deleted=true) toan bo thue cua batch (giu lich su). Tra ve so
   * dong bi tat.
   */
  @Modifying
  @Transactional
  @Query(
      "update VariantImportTax t set t.deleted = true"
          + " where t.batchId = :batchId and t.deleted = false")
  int deactivateByBatchId(UUID batchId);
}
