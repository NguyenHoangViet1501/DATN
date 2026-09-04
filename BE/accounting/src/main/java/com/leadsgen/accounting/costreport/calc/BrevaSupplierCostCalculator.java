package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng BREVA (Print Logistics US) — tag bảng giá {@code Breva} (2 location: "Print
 * Logistics US" và "Print Logistics US TTS"). Dùng công thức chuẩn ({@link
 * StandardSupplierCostCalculator}), lệch 3 chỗ — đều là LUẬT THU của xưởng:
 *
 * <ul>
 *   <li><b>Phí in theo THỨ TỰ mặt</b>, không theo vị trí mặt: bảng giá khai "1st Print Price" /
 *       "2nd Print Price" thay cho Front/Back. Đơn in 2 mặt = {@code blank + 1st + 2nd} (CỘNG cả
 *       hai, không phải lấy giá 2nd thay thế) — xem {@link #printFeeOf}.
 *   <li><b>Label</b> = ĐÚNG giá bảng giá của SKU order-with-label (1 lần / package), HOẶC {@code
 *       0.30 / package} khi package không có giá label mà đơn ship trong US bằng ECONOMY / STANDARD
 *       / EXPRESS. Hai khoản LOẠI TRỪ nhau — xem {@link #labelByLine}.
 *   <li><b>KHÔNG thu thuế</b> → cột tax luôn 0, xem {@link #taxOf}.
 * </ul>
 *
 * <p><b>Ship theo CÂN cho một số shortcode</b> (bảng giá trả sup không khai cột ship nào): xem
 * {@link #shippingPairs}. Shortcode không có trong bảng bậc cân → ship = 0. Priority / Sleeve /
 * Neck Label cũng để trống ("Na") nên bằng 0 — xưởng khai thêm là tự tính, không phải sửa gì ở đây.
 */
@Component
public class BrevaSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Print Logistics US". */
  public static final String TAG = "Breva";

  private static final String FIRST = SupplierFeeTypes.FIRST_PRINT;
  private static final String SECOND = SupplierFeeTypes.SECOND_PRINT;
  private static final String SLEEVE = SupplierFeeTypes.SLEEVE_PRINT;

  /**
   * Phí nhãn ship của đơn trong US: 0.30 / package. Bảng giá không có cột này (bảng giá chỉ khai
   * 0.30 ở cột Label của SKU order-with-label) nên phải code cứng — đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal US_LABEL_FEE = new BigDecimal("0.30");

  /** Method ship trong US bị thu phí nhãn 0.30 (PRIORITY_EXPRESS thì KHÔNG). */
  private static final Set<ShippingMethod> US_LABEL_FEE_METHODS =
      Set.of(ShippingMethod.ECONOMY, ShippingMethod.STANDARD, ShippingMethod.EXPRESS);

  /** Xưởng sở hữu bảng giá ship theo cân (khớp cột Location của file khi import). */
  private static final String SHIP_TABLE_WORKSHOP = TAG;

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Ship = giá của MỘT BẬC CÂN, thu 1 lần / shipment — chỉ cho hàng US gửi {@code STANDARD} và chỉ
   * những SHORTCODE có trong bảng bậc cân của xưởng.
   *
   * <p>Danh sách shortcode được áp là DỮ LIỆU chứ không phải code: file import khai mỗi shortcode
   * một dòng (cột Product của mẫu import = shortcode), nên thêm/bớt sản phẩm chỉ cần import lại,
   * không phải sửa code + deploy. Shortcode không có trong bảng → không gán giá → <b>ship = 0</b>
   * (khác {@link RockySupplierCostCalculator}: xưởng đó ship hoàn toàn theo cân nên thiếu bậc là
   * đánh dấu thiếu giá).
   *
   * <p>Nước: bảng chỉ khai {@code US} nên đơn ngoài US tra không ra và thành 0 — không cần lọc nước
   * riêng. Bang xa (AK/HI/PR/GU) tính CHUNG như US, đúng nghiệp vụ "US không phân biệt xa gần":
   * ISO2 của mọi địa chỉ Mỹ đều là {@code US}.
   *
   * <p>Cân cả kiện = {@code Σ Weight(gram) × qty} của các dòng ĐƯỢC ÁP; nặng hơn bậc cuối (9.000g)
   * thì kẹp ở giá bậc cuối.
   */
  @Override
  protected Map<String, BigDecimal[]> shippingPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new LinkedHashMap<>();
    Map<String, List<SupplierCostLine>> byShipment = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      if (weightPriced(line, prices)) {
        byShipment.computeIfAbsent(line.shipmentKey(), k -> new ArrayList<>()).add(line);
      }
    }
    byShipment.forEach((shipmentKey, group) -> putShipmentPrice(group, prices, pairs));
    return pairs;
  }

  /** Dòng có thuộc luật ship theo cân: method STANDARD + shortcode có bậc trong bảng. */
  private static boolean weightPriced(SupplierCostLine line, SupplierPriceLookup prices) {
    return line.variantId() != null
        && ShippingMethod.STANDARD == line.shippingMethod()
        && !tiersOf(line, prices).isEmpty();
  }

  private static NavigableMap<Integer, BigDecimal> tiersOf(
      SupplierCostLine line, SupplierPriceLookup prices) {
    if (line.productShortcode() == null) {
      return Collections.emptyNavigableMap();
    }
    return prices.weightShipTiers(
        SHIP_TABLE_WORKSHOP,
        line.country(),
        line.productShortcode().trim().toUpperCase(Locale.ROOT),
        line.priceAt());
  }

  /** Giá của 1 kiện: gán cho dòng đầu, các dòng còn lại 0 để không thu hai lần. */
  private static void putShipmentPrice(
      List<SupplierCostLine> group, SupplierPriceLookup prices, Map<String, BigDecimal[]> pairs) {
    BigDecimal gram = totalGram(group, prices);
    if (gram == null) {
      return; // xưởng chưa khai Weight (gram) → không đoán cân, để ship 0
    }
    NavigableMap<Integer, BigDecimal> tiers = tiersOf(group.get(0), prices);
    Map.Entry<Integer, BigDecimal> tier = tiers.ceilingEntry(gramCeil(gram));
    BigDecimal price = tier != null ? tier.getValue() : tiers.lastEntry().getValue();
    for (int i = 0; i < group.size(); i++) {
      BigDecimal first = i == 0 ? price : BigDecimal.ZERO;
      pairs.put(group.get(i).lineKey(), new BigDecimal[] {first, BigDecimal.ZERO});
    }
  }

  /** Cân cả kiện = tổng {@code Weight (gram) × qty}; null nếu có dòng chưa khai cân. */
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

  /** Gram làm tròn LÊN số nguyên để so bậc: 250.4g đã phải vượt bậc 250g. */
  private static int gramCeil(BigDecimal gram) {
    return gram.setScale(0, java.math.RoundingMode.CEILING).intValueExact();
  }

  /**
   * Phí in của 1 sản phẩm = <b>giá mặt thứ nhất + giá mặt thứ hai + …</b> theo TỔNG số mặt in của
   * dòng, KHÔNG phân biệt front / back / sleeve: bảng giá xưởng này khai theo thứ tự mặt nên "mặt
   * đầu tiên" ăn giá {@code 1st Print Price} dù report ghi mặt đó là front hay back.
   *
   * <ul>
   *   <li>1 mặt → {@code 1st}
   *   <li>2 mặt → {@code 1st + 2nd} (nghiệp vụ chốt: CỘNG, không thay thế)
   *   <li>từ 3 mặt → {@code 1st + 2nd + Sleeve × (số mặt − 2)} — bảng giá chỉ khai tới mặt 2, các
   *       mặt sau ăn giá Sleeve Print. Cột Sleeve hiện để trống ("Na") nên thực tế bằng {@code 1st
   *       + 2nd}; xưởng khai giá Sleeve là tự tính.
   * </ul>
   */
  @Override
  protected BigDecimal printFeeOf(SupplierCostLine line, SupplierPriceLookup prices) {
    SupplierCostSides sides = line.sides();
    int total = sides.front() + sides.back() + sides.other();
    if (total <= 0) {
      return BigDecimal.ZERO;
    }
    String variantId = line.variantId();
    LocalDateTime at = line.priceAt();
    BigDecimal fee = SupplierCostFormulas.nz(prices.printFee(variantId, FIRST, at));
    if (total >= 2) {
      fee = fee.add(SupplierCostFormulas.nz(prices.printFee(variantId, SECOND, at)));
    }
    if (total > 2) {
      BigDecimal extra = SupplierCostFormulas.nz(prices.printFee(variantId, SLEEVE, at));
      fee = fee.add(extra.multiply(BigDecimal.valueOf(total - 2L)));
    }
    return fee;
  }

  /**
   * Breva KHÔNG thu thuế → cột tax luôn 0, bỏ toàn bộ luật thuế của công thức chuẩn: cả VAT/IOSS
   * ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu mà tầng điều phối đã gắn vào {@code
   * line.tax().surcharge()}.
   *
   * <p>Không chặn ở tầng điều phối vì khoản thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có
   * dòng ở xưởng khác — chặn ở đây thì chỉ dòng của Breva bỏ thuế, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label = <b>giá label của SKU order-with-label</b> (bảng giá khai 0.30 / 0.00 → 1 lần /
   * package, KHÔNG phụ phí mỗi item), <b>hoặc 0.30 / package</b> khi package không có giá label mà
   * đơn ship trong US. Hai khoản KHÔNG cộng dồn: đơn order-with-label chỉ trả đúng giá bảng giá.
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * (44 dòng, tất cả đều thuộc category "Order With Label") — KHÔNG dùng cờ addon của report, giống
   * Helia / Swift POD / Gearment.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = labelPairs(lines, prices);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "một lần / package".
    Map<String, BigDecimal> out = new HashMap<>(labelPriceByPackage(lines, prices));
    out.putAll(
        SupplierUsPackageFee.perPackage(
            lines,
            prices,
            US_LABEL_FEE_METHODS,
            US_LABEL_FEE,
            SupplierUsPackageFee.packagesOf(lines, pairs.keySet())));
    return out;
  }
}
