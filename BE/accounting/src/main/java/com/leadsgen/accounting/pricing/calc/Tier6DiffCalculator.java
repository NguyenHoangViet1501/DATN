package com.leadsgen.accounting.pricing.calc;

import com.leadsgen.accounting.pricing.dto.OracleTier6Row;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Đối chiếu bảng giá tier 6 lấy từ Oracle với giá đang lưu, phân dòng thành đổi giá / thêm mới /
 * giữ nguyên / SKU không khớp. Thuần tính toán: KHÔNG bean, KHÔNG repository — dữ liệu vào đã nạp
 * sẵn qua tham số (§1.5.1), nên test bằng {@code new} trực tiếp.
 *
 * <p>Quy ước khớp với {@code Tier6ImportServiceImpl} (luồng import file) để xem trước nói đúng cái
 * sẽ xảy ra: gom theo SKU (dòng sau ghi đè dòng trước cùng SKU), giá làm tròn 2 số HALF_UP, và MỌI
 * variant cùng SKU (khác location) đều nhận giá đó.
 */
public final class Tier6DiffCalculator {

  private static final int PRICE_SCALE = 2;

  /**
   * @param oracleRows dòng Oracle trả về (có thể trùng SKU, có thể thiếu giá).
   * @param variantsBySku variant hiện có trong hệ thống, gom theo SKU (đã nạp sẵn từ repository).
   */
  public Tier6Diff diff(
      List<OracleTier6Row> oracleRows, Map<String, List<VariantTier6Snapshot>> variantsBySku) {
    Map<String, OracleTier6Row> latestBySku = new LinkedHashMap<>();
    int skipped = 0;
    for (OracleTier6Row row : oracleRows) {
      if (isUsable(row)) {
        latestBySku.put(row.sku(), row); // dòng sau cùng SKU ghi đè (như luồng import file)
      } else {
        skipped++;
      }
    }

    List<Tier6DiffRow> rows = new ArrayList<>();
    Counters counters = new Counters();
    for (OracleTier6Row row : latestBySku.values()) {
      classify(row, variantsBySku.get(row.sku()), rows, counters);
    }
    return new Tier6Diff(
        oracleRows.size(),
        latestBySku.size(),
        skipped,
        counters.changed,
        counters.added,
        counters.unchanged,
        counters.skuNotFound,
        List.copyOf(rows));
  }

  /**
   * Gom giá theo SKU đúng quy ước của {@link #diff} (bỏ dòng thiếu SKU/giá, dòng sau ghi đè, làm
   * tròn 2 số) — dùng khi ÁP giá thật để cái được ghi khớp cái đã xem trước.
   */
  public Map<String, BigDecimal> pricesBySku(List<OracleTier6Row> oracleRows) {
    Map<String, BigDecimal> prices = new LinkedHashMap<>();
    for (OracleTier6Row row : oracleRows) {
      if (isUsable(row)) {
        prices.put(row.sku(), row.price().setScale(PRICE_SCALE, RoundingMode.HALF_UP));
      }
    }
    return prices;
  }

  /** Số dòng Oracle không dùng được (thiếu SKU hoặc không có giá tier 6). */
  public int countSkipped(List<OracleTier6Row> oracleRows) {
    return (int) oracleRows.stream().filter(row -> !isUsable(row)).count();
  }

  /** Xếp loại 1 SKU: không có variant → SKU_NOT_FOUND; có thì so giá từng variant. */
  private void classify(
      OracleTier6Row row,
      List<VariantTier6Snapshot> variants,
      List<Tier6DiffRow> rows,
      Counters counters) {
    BigDecimal newPrice = row.price().setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    if (variants == null || variants.isEmpty()) {
      counters.skuNotFound++;
      rows.add(toRow(Tier6DiffAction.SKU_NOT_FOUND, row, null, null, newPrice));
      return;
    }
    for (VariantTier6Snapshot variant : variants) {
      BigDecimal oldPrice = variant.currentPrice();
      if (oldPrice == null) {
        counters.added++;
        rows.add(toRow(Tier6DiffAction.ADDED, row, variant, null, newPrice));
      } else if (oldPrice.compareTo(newPrice) == 0) {
        counters.unchanged++; // chỉ đếm, không đưa vào danh sách hiển thị
      } else {
        counters.changed++;
        rows.add(toRow(Tier6DiffAction.CHANGED, row, variant, oldPrice, newPrice));
      }
    }
  }

  /** Dòng Oracle chỉ dùng được khi có SKU và có giá tier 6. */
  private static boolean isUsable(OracleTier6Row row) {
    return row.sku() != null && !row.sku().isBlank() && row.price() != null;
  }

  private static Tier6DiffRow toRow(
      Tier6DiffAction action,
      OracleTier6Row row,
      VariantTier6Snapshot variant,
      BigDecimal oldPrice,
      BigDecimal newPrice) {
    return new Tier6DiffRow(
        action,
        row.sku(),
        variant == null ? null : variant.variantId(),
        row.shortcode(),
        row.productName(),
        row.sizeName(),
        row.colorName(),
        row.locationTag(),
        oldPrice,
        newPrice);
  }

  /** Bộ đếm nội bộ — gom 4 biến đếm để helper không phải trả về nhiều giá trị. */
  private static final class Counters {
    private int changed;
    private int added;
    private int unchanged;
    private int skuNotFound;
  }
}
