package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceSheet;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Header + Blank Price giá trả sup. Khoá 1 bản active / (variant, window). */
public interface SupplierPriceSheetRepository extends JpaRepository<SupplierPriceSheet, Long> {

  /** Soft-delete bản đang hiệu lực của 1 variant TRONG CÙNG window (bulk, chạy ngay). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierPriceSheet s set s.active = false"
          + " where s.variantId = :variantId and s.applyFrom = :applyFrom and s.active = true")
  int deactivateActive(String variantId, LocalDateTime applyFrom);

  /** Thu hồi 1 lần import: tắt active toàn bộ bản giá của batch (giữ lịch sử). */
  @Modifying
  @Transactional
  @Query(
      "update SupplierPriceSheet s set s.active = false"
          + " where s.batchId = :batchId and s.active = true")
  int deactivateByBatchId(UUID batchId);

  /** Upsert import: 1 bản active theo (variant, window). */
  Optional<SupplierPriceSheet> findByVariantIdAndApplyFrom(
      String variantId, LocalDateTime applyFrom);

  /** Batch theo variant (tra cứu / hiển thị) — tránh N+1. */
  List<SupplierPriceSheet> findByVariantIdIn(Collection<String> variantIds);

  /**
   * Các ĐỢT giá đang active của một/nhiều location (xưởng) — cho chức năng "đối soát lại theo bảng
   * giá ngày …". Gom theo (apply_from, apply_to, file nguồn) để mỗi lần import hiện một dòng.
   */
  @Query(
      "select s.applyFrom as applyFrom, s.applyTo as applyTo, s.sourceFile as sourceFile,"
          + " count(s) as rowCount from SupplierPriceSheet s"
          + " where s.active = true and s.locationId in :locationIds"
          + " group by s.applyFrom, s.applyTo, s.sourceFile"
          + " order by s.applyFrom desc")
  List<PriceWindowRow> findWindowsByLocationIds(Collection<String> locationIds);

  /** Một đợt giá của xưởng, dạng chỉ-đọc cho danh sách lựa chọn. */
  interface PriceWindowRow {
    LocalDateTime getApplyFrom();

    LocalDateTime getApplyTo();

    String getSourceFile();

    long getRowCount();
  }

  /** Shortcode ĐANG có giá trả sup (bảng giá chỉ hiện những sản phẩm này). */
  @Query("select distinct s.productShortcode from SupplierPriceSheet s")
  List<String> findDistinctShortcodes();

  /** Trong tập variant truyền vào, variant nào ĐANG có giá trả sup. */
  @Query("select distinct s.variantId from SupplierPriceSheet s where s.variantId in :variantIds")
  List<String> findPricedVariantIds(Collection<String> variantIds);
}
