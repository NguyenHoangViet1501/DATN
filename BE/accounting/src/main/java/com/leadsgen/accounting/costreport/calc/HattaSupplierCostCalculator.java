package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng TEXTILDRUCK — tag bảng giá {@code Hatta} (xưởng ở Đức). Chỉ thu <b>base</b> và
 * <b>ship</b>: không phí label, không thuế.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty} theo công thức chuẩn.
 *   <li><b>Ship</b> = bậc cân của cả kiện <b>+ phụ phí {@link #HANDLING_FEE}</b>, thu 1 lần /
 *       shipment và CHỈ cho method {@code STANDARD} — xem {@link #shippingPairs}.
 *   <li><b>Label</b> = 0 ({@link #labelByLine}) và <b>Tax</b> = 0 ({@link
 *       StandardNoTaxSupplierCostCalculator}) — nghiệp vụ đã chốt xưởng không thu hai khoản này.
 * </ul>
 */
@Component
public class HattaSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Textildruck". */
  public static final String TAG = "Hatta";

  /**
   * Phụ phí cộng thêm vào giá ship của MỖI KIỆN, ngoài giá bậc cân. Bảng giá không có cột này nên
   * code cứng — đổi mức thì sửa hằng số này.
   */
  private static final BigDecimal HANDLING_FEE = new BigDecimal("0.66");

  /** Nhóm "mọi sản phẩm" — nước không tách nhóm thì giá nằm ở đây. */
  private static final String GROUP_ALL = "ALL";

  /** Nhóm ly/cốc (chỉ Đức tách): nhận theo TÊN sản phẩm chứa "mug". */
  private static final String GROUP_MUG = "MUG";

  /** Nhóm hàng còn lại của nước có tách nhóm. */
  private static final String GROUP_OTHER = "OTHER_PRODUCTS";

  /** Chuỗi nhận dạng nhóm mug trong TÊN sản phẩm (so ở dạng chữ thường). */
  private static final String MUG_MARK = "mug";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Cột label LUÔN 0: xưởng không thu phí order-with-label. Chặn cứng ở đây thay vì dựa vào việc
   * bảng giá để trống — bảng giá có khai giá label thì cũng KHÔNG được thu.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return Map.of();
  }

  /**
   * Ship = giá bậc cân của cả kiện + {@link #HANDLING_FEE}, thu 1 lần / shipment.
   *
   * <ol>
   *   <li>Chỉ method {@code STANDARD} có giá; method khác → ship 0 (xưởng không khai).
   *   <li>Cân cả kiện = {@code Σ Weight(gram) × qty} các dòng cùng shipment.
   *   <li>Bậc = trần nhỏ nhất còn chứa được cân đó; nặng hơn bậc cuối (25.000g) thì kẹp bậc cuối.
   *   <li>Nhóm sản phẩm: Đức tách {@code MUG} / {@code OTHER_PRODUCTS}, nước khác dùng {@code ALL}
   *       — thử nhóm của kiện trước, không có thì lùi về {@code ALL}.
   * </ol>
   *
   * <p>Không tra được (nước chưa có trong bảng bậc, hoặc thiếu {@code Weight (gram)}) thì KHÔNG gán
   * giá → dòng ra ship 0. Cố ý KHÔNG đánh dấu thiếu giá như {@link RockySupplierCostCalculator}:
   * bảng của xưởng này chỉ khai EU + GB nên đơn ngoài vùng đó là "không thu ship", không phải
   * "thiếu dữ liệu".
   */
  @Override
  protected Map<String, BigDecimal[]> shippingPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new LinkedHashMap<>();
    Map<String, List<SupplierCostLine>> byShipment = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      if (line.variantId() != null && ShippingMethod.STANDARD == line.shippingMethod()) {
        byShipment.computeIfAbsent(line.shipmentKey(), k -> new ArrayList<>()).add(line);
      }
    }
    byShipment.forEach((shipmentKey, group) -> putShipmentPrice(group, prices, pairs));
    return pairs;
  }

  /** Giá của 1 kiện: gán cho dòng đầu, các dòng còn lại 0 để không thu hai lần. */
  private static void putShipmentPrice(
      List<SupplierCostLine> group, SupplierPriceLookup prices, Map<String, BigDecimal[]> pairs) {
    BigDecimal price = shipmentPrice(group, prices);
    if (price == null) {
      return;
    }
    for (int i = 0; i < group.size(); i++) {
      BigDecimal first = i == 0 ? price : BigDecimal.ZERO;
      pairs.put(group.get(i).lineKey(), new BigDecimal[] {first, BigDecimal.ZERO});
    }
  }

  /** Giá bậc cân + phụ phí; null = không tra được. */
  private static BigDecimal shipmentPrice(
      List<SupplierCostLine> group, SupplierPriceLookup prices) {
    BigDecimal gram = totalGram(group, prices);
    if (gram == null) {
      return null;
    }
    NavigableMap<Integer, BigDecimal> tiers = tiersOf(group, prices);
    if (tiers.isEmpty()) {
      return null;
    }
    Map.Entry<Integer, BigDecimal> tier = tiers.ceilingEntry(gramCeil(gram));
    BigDecimal base = tier != null ? tier.getValue() : tiers.lastEntry().getValue();
    return base.add(HANDLING_FEE);
  }

  /** Bậc cân của nước nhận: thử nhóm của kiện trước, không có thì về nhóm {@code ALL}. */
  private static NavigableMap<Integer, BigDecimal> tiersOf(
      List<SupplierCostLine> group, SupplierPriceLookup prices) {
    SupplierCostLine head = group.get(0);
    NavigableMap<Integer, BigDecimal> byGroup =
        prices.weightShipTiers(TAG, head.country(), productGroupOf(group), head.priceAt());
    if (!byGroup.isEmpty()) {
      return byGroup;
    }
    return prices.weightShipTiers(TAG, head.country(), GROUP_ALL, head.priceAt());
  }

  /**
   * Nhóm của cả KIỆN: chỉ kiện TOÀN mug mới ăn giá mug, kiện trộn mug với hàng khác tính theo
   * {@code OTHER_PRODUCTS} — xưởng gộp một kiện thì thu một giá, và "hàng khác" là nhóm bao trùm.
   *
   * <p>Nhận mug bằng <b>TÊN sản phẩm</b> chứa "mug" (không phân biệt hoa/thường): shortcode của
   * xưởng này không có token chung nào để nhận ({@code EUACCM}, {@code EUMM}, {@code EUTDSM10}…),
   * còn tên thì nói rõ — "Ceramic Mug 11oz", "Glitter Mug 11oz (EU)". Hàng không có chữ "mug" trong
   * tên (vd "Mason Jar 14oz") tính là hàng khác.
   */
  private static String productGroupOf(List<SupplierCostLine> group) {
    return group.stream().allMatch(HattaSupplierCostCalculator::isMug) ? GROUP_MUG : GROUP_OTHER;
  }

  private static boolean isMug(SupplierCostLine line) {
    String name = line.productName();
    return name != null && name.toLowerCase(Locale.ROOT).contains(MUG_MARK);
  }

  /**
   * Cân cả kiện = tổng {@code Weight (gram) × qty}; null nếu có dòng xưởng chưa khai cân — không
   * đoán bừa cân của sản phẩm.
   */
  private static BigDecimal totalGram(List<SupplierCostLine> group, SupplierPriceLookup prices) {
    BigDecimal total = BigDecimal.ZERO;
    for (SupplierCostLine line : group) {
      BigDecimal gram = prices.weightGram(line.variantId(), line.priceAt());
      if (gram == null) {
        return null;
      }
      total = total.add(gram.multiply(BigDecimal.valueOf(line.safeQty())));
    }
    return total;
  }

  /** Gram làm tròn LÊN số nguyên để so bậc: 100.4g đã phải vượt bậc 100g. */
  private static int gramCeil(BigDecimal gram) {
    return gram.setScale(0, RoundingMode.CEILING).intValueExact();
  }
}
