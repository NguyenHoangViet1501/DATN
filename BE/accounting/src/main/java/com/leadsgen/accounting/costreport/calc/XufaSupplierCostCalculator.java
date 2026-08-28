package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng XUFA. Base + ship theo bảng giá, KHÔNG thuế — trừ một luật riêng: 4 shortcode phụ
 * kiện ship EXPRESS vào US/WW thì giá ship tính THEO CÂN của cả kiện, không lấy giá bảng giá.
 *
 * <p><b>Khoá tra là TÊN LOCATION, không phải tag.</b> Tag {@code China} gom 5 xưởng khác nhau
 * (Champy, EffiPrint, Xufa, Tayna, TianLong) — xem {@code
 * SupplierCostCalculationService#workshopKeyOf}.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá hiện chỉ khai Blank Price
 *       (4.70 cho phụ kiện, 29–34 cho giày), không cột mặt in nào.
 *   <li><b>Ship thường</b> = giá bảng giá theo method × zone. Xưởng khai {@code first = adding} nên
 *       thực chất thu THEO ITEM: {@code STANDARD} 2–5, {@code EXPRESS} 8 (US) / 6 (WW).
 *   <li><b>Ship theo cân</b> — {@link #WEIGHT_TIER_SHORTCODES} ({@code ACC, ASC, AMBCC, ACCBH}) khi
 *       method {@code EXPRESS} và zone US/WW: cân cả kiện = {@code Weight (gram) × qty} cộng dồn
 *       các dòng cùng shipment, đổi ra kg rồi tra bậc {@link #WEIGHT_TIERS} — 0.5kg/18$, 1kg/24$,
 *       1.5kg/30$, 2kg/36$. Thu 1 LẦN cho cả kiện (bảng bậc là giá của một kiện hàng, không phải
 *       giá mỗi item). 4 shortcode này KHÔNG có giá EXPRESS trong bảng giá — đúng như xưởng khai.
 *   <li><b>Ship vào bang xa</b> — xưởng không khai giá {@code US_STATE} nên dùng giá {@code US} đất
 *       liền; zone đó chỉ xuất hiện vì xưởng KHÁC cùng tag khai nó — xem {@link #sheetPair}.
 *   <li><b>Label</b> = giá label của SKU order-with-label, 1 lần / package. Bảng giá chưa khai.
 *   <li><b>Tax</b> = 0.
 * </ul>
 *
 * <p><b>Quá 2kg thì CHƯA có quy tắc</b>: dòng bị đánh dấu thiếu giá kèm lý do thay vì bịa số hoặc
 * lặng lẽ lấy bậc 36$ — xem {@link #shippingPairs}. 120g/sản phẩm nên phải từ 17 item mới vượt.
 */
@Component
public class XufaSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** TÊN location (locations.name), KHÔNG phải tag — tag của xưởng này là {@code China}. */
  public static final String LOCATION_NAME = "Xufa";

  /** Shortcode tính ship theo cân khi đi EXPRESS (phụ kiện: ví, túi, dây…). */
  static final Set<String> WEIGHT_TIER_SHORTCODES = Set.of("ACC", "ASC", "AMBCC", "ACCBH");

  /**
   * Bậc cân (gram) → giá ship CẢ KIỆN. {@link TreeMap} để luôn duyệt từ bậc nhỏ nhất — {@code
   * Map.of} không giữ thứ tự nên tra bậc sẽ ra bậc bất kỳ.
   */
  private static final NavigableMap<Integer, BigDecimal> WEIGHT_TIERS =
      new TreeMap<>(
          Map.of(
              500, new BigDecimal("18.00"),
              1000, new BigDecimal("24.00"),
              1500, new BigDecimal("30.00"),
              2000, new BigDecimal("36.00")));

  private static final int MAX_TIER_GRAM = 2000;

  @Override
  public String workshopTag() {
    return LOCATION_NAME;
  }

  /**
   * Giá ship của từng dòng. Dòng KHÔNG thuộc luật cân → nguyên nhánh chuẩn (tra bảng giá theo
   * method × zone).
   *
   * <p>Dòng thuộc luật cân: cân của CẢ SHIPMENT quyết định một mức giá duy nhất, nên gán {@code
   * [giá, 0]} cho một dòng đại diện và {@code [0, 0]} cho các dòng còn lại — {@code
   * allocatePerShipment} sẽ thu đúng một lần. Cân vượt bậc cuối hoặc xưởng không khai cân thì KHÔNG
   * gán gì: dòng đó ra ship 0 và {@link #calculate} đánh dấu thiếu giá.
   */
  @Override
  protected Map<String, BigDecimal[]> shippingPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new LinkedHashMap<>();
    Map<String, List<SupplierCostLine>> byShipment = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      if (weightPriced(line, prices)) {
        byShipment.computeIfAbsent(line.shipmentKey(), k -> new ArrayList<>()).add(line);
        continue;
      }
      BigDecimal[] pair = sheetPair(line, prices);
      if (pair != null) {
        pairs.put(line.lineKey(), pair);
      }
    }
    byShipment.forEach((shipmentKey, group) -> putWeightPrice(group, prices, pairs));
    return pairs;
  }

  /**
   * Giá ship theo bảng giá, THÊM một fallback riêng của xưởng này: đơn vào bang xa ({@code
   * US_STATE}: AK/HI/PR/GU) mà xưởng không khai giá riêng thì dùng giá {@code US} đất liền.
   *
   * <p>Vì sao chỉ xưởng này cần: membership zone lưu theo TAG, mà tag {@code China} gom 5 xưởng —
   * Champy khai {@code US_STATE} nên MỌI xưởng cùng tag đều thấy zone đó, kể cả Xufa (bảng giá chỉ
   * có US và WW). Không có fallback thì đơn Hawaii/Alaska của Xufa ra ship 0 chỉ vì xưởng KHÁC khai
   * nhóm bang.
   *
   * <p>Cố ý KHÔNG sửa {@link SupplierCostFormulas#shippingPair} dùng chung: 4 xưởng có khai {@code
   * US_STATE} (CustomCat, Swift POD, Gearment, Champy) đều khai đủ 100% variant nên nhánh này không
   * bao giờ chạy cho họ — nhưng đây là quy ước riêng của xưởng dùng chung tag, không phải luật
   * chung, nên để trong nhà mình. Xưởng China khác cần thì lúc đó mới rút lên lớp cha (§1.5.2).
   */
  private static BigDecimal[] sheetPair(SupplierCostLine line, SupplierPriceLookup prices) {
    BigDecimal[] pair = SupplierCostFormulas.shippingPair(line, prices);
    if (pair != null || line.shippingMethod() == null || line.variantId() == null) {
      return pair;
    }
    String zone = prices.zone(line.variantId(), line.locationId(), line.country(), line.addState());
    if (!ShippingZones.US_STATE.equals(zone)) {
      return null;
    }
    BigDecimal[] mainland =
        prices.shipping(line.variantId(), line.shippingMethod(), ShippingZones.US, line.priceAt());
    return mainland == null
        ? null
        : new BigDecimal[] {
          SupplierCostFormulas.nz(mainland[0]), SupplierCostFormulas.nz(mainland[1])
        };
  }

  /** Giá theo cân của 1 shipment: gán cho dòng đầu, các dòng còn lại 0 để không thu hai lần. */
  private static void putWeightPrice(
      List<SupplierCostLine> group, SupplierPriceLookup prices, Map<String, BigDecimal[]> pairs) {
    BigDecimal price = tierPrice(totalGram(group, prices));
    if (price == null) {
      return; // vượt bậc cuối / thiếu cân → để calculate() đánh dấu thiếu giá
    }
    for (int i = 0; i < group.size(); i++) {
      BigDecimal first = i == 0 ? price : BigDecimal.ZERO;
      pairs.put(group.get(i).lineKey(), new BigDecimal[] {first, BigDecimal.ZERO});
    }
  }

  /**
   * Cân của cả shipment = tổng {@code Weight (gram) × qty} các dòng thuộc luật cân. null nếu có
   * dòng xưởng không khai cân — không đoán bừa cân của sản phẩm.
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

  /** Bậc cân đầu tiên chứa được số gram này; null = chưa khai cân hoặc vượt bậc cuối (2kg). */
  private static BigDecimal tierPrice(BigDecimal gram) {
    if (gram == null || gram.compareTo(BigDecimal.valueOf(MAX_TIER_GRAM)) > 0) {
      return null;
    }
    Map.Entry<Integer, BigDecimal> tier = WEIGHT_TIERS.ceilingEntry(gramCeil(gram));
    return tier == null ? null : tier.getValue();
  }

  /** Gram làm tròn LÊN số nguyên để so bậc: 500.4g vẫn phải vượt bậc 500g. */
  private static int gramCeil(BigDecimal gram) {
    return gram.setScale(0, java.math.RoundingMode.CEILING).intValueExact();
  }

  /**
   * Dòng có thuộc luật ship theo cân: shortcode trong danh sách + EXPRESS + zone US/US_STATE/WW.
   */
  private static boolean weightPriced(SupplierCostLine line, SupplierPriceLookup prices) {
    if (line.variantId() == null
        || line.productShortcode() == null
        || ShippingMethod.EXPRESS != line.shippingMethod()) {
      return false;
    }
    if (!WEIGHT_TIER_SHORTCODES.contains(line.productShortcode().trim().toUpperCase(Locale.ROOT))) {
      return false;
    }
    String zone = prices.zone(line.variantId(), line.locationId(), line.country(), line.addState());
    return ShippingZones.US.equals(zone)
        || ShippingZones.US_STATE.equals(zone)
        || ShippingZones.WW.equals(zone);
  }

  /**
   * Chạy công thức chuẩn rồi đánh dấu THIẾU GIÁ cho dòng thuộc luật cân mà không tra được bậc (cân
   * vượt 2kg hoặc xưởng chưa khai cân). Ra 0 âm thầm ở cột ship là ca tệ nhất: package vẫn "khớp"
   * hay "lệch" bằng một con số sai.
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    Map<String, BigDecimal[]> pairs = shippingPairs(orderLines, prices);
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    Map<String, SupplierCostLine> lineByKey = new LinkedHashMap<>();
    orderLines.forEach(l -> lineByKey.put(l.lineKey(), l));
    for (SupplierCostLineResult row : rows) {
      SupplierCostLine line = lineByKey.get(row.lineKey());
      boolean missingTier =
          line != null && weightPriced(line, prices) && !pairs.containsKey(line.lineKey());
      out.add(
          missingTier
              ? SupplierCostLineResult.missing(
                  row.lineKey(), "kiện vượt 2kg hoặc thiếu Weight (gram) — chưa có bậc giá ship")
              : row);
    }
    return out;
  }
}
