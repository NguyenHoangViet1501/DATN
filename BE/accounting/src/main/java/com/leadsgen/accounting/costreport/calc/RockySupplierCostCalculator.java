package com.leadsgen.accounting.costreport.calc;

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
 * Giá vốn xưởng ROCKY (Print Logistics) — công thức chuẩn ({@link StandardSupplierCostCalculator})
 * cho base/label, riêng SHIP tính THEO CÂN của cả kiện.
 *
 * <p><b>Chung một bảng giá cho cả Rocky và Rocky UK</b>: file trả sup khai cả 2 nhãn ở cột Location
 * và luật thu y nhau, nên 2 tag dùng CÙNG công thức — xem {@link RockyUkSupplierCostCalculator}.
 *
 * <ul>
 *   <li><b>Ship theo cân</b> (thay hẳn giá ship theo zone trong bảng giá trả sup): cân cả kiện =
 *       {@code Σ Weight(gram) × qty} các dòng cùng shipment, tra bảng bậc của NƯỚC NHẬN — xem
 *       {@link #shippingPairs}. Thu 1 lần / shipment.
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}; <b>Label</b> = cột label của bảng giá
 *       (hiện xưởng để trống nên ra 0).
 *   <li><b>Tax</b> = 0 — nghiệp vụ chưa chốt, xem {@link #taxOf}.
 * </ul>
 */
@Component
public class RockySupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Print Logistics". */
  public static final String TAG = "Rocky";

  /**
   * Xưởng SỞ HỮU bảng giá ship theo cân. Rocky UK kế thừa class này nên cũng đọc bảng của {@code
   * Rocky}: hai bên giá y nhau từng đồng nên nhập một bộ là đủ, đỡ nguy cơ hai bộ lệch nhau. Khi
   * nào UK có giá riêng thì override hằng này ở class UK.
   */
  private static final String SHIP_TABLE_WORKSHOP = TAG;

  /** Nhóm "mọi sản phẩm" — nước nào không tách nhóm thì giá nằm ở đây. */
  private static final String GROUP_ALL = "ALL";

  /** Nhóm poster (chỉ GB đang tách): nhận theo shortcode chứa "POSTER". */
  private static final String GROUP_POSTER = "POSTER";

  /** Nhóm hàng còn lại của nước có tách nhóm. */
  private static final String GROUP_OTHER = "OTHER_PRODUCTS";

  private static final String POSTER_MARK = "POSTER";

  /** Nước DUY NHẤT xưởng thu thuế — xem {@link #taxOf}. */
  private static final String TAX_COUNTRY = "PL";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /** Xưởng đọc bảng giá ship theo cân — Rocky UK dùng chung bảng của Rocky. */
  protected String shipTableWorkshop() {
    return SHIP_TABLE_WORKSHOP;
  }

  /**
   * Ship = giá của MỘT BẬC CÂN, thu 1 lần / shipment.
   *
   * <p>Luật chọn bậc (theo nghiệp vụ xưởng khai):
   *
   * <ol>
   *   <li>Cân cả kiện = {@code Σ Weight(gram) × qty} các dòng cùng shipment.
   *   <li>Lấy bậc NHỎ NHẤT còn chứa được cân đó (≤249g → cột 249).
   *   <li><b>Vượt bậc cuối thì KẸP ở bậc cuối</b>: GB chỉ khai tới 4999g nên kiện nặng hơn vẫn tính
   *       giá cột 4999. Đây là điểm KHÁC {@link XufaSupplierCostCalculator} (vượt bậc là đánh dấu
   *       thiếu giá) — hai xưởng hai luật, cố ý không gom.
   *   <li>Nhóm sản phẩm: nước có tách nhóm (GB) thì kiện toàn poster ăn giá {@code POSTER}, còn lại
   *       ăn {@code OTHER_PRODUCTS}; nước không tách nhóm dùng {@code ALL}.
   * </ol>
   *
   * <p>Không tra được (nước không có trong bảng, hoặc thiếu cân của sản phẩm) thì KHÔNG gán giá:
   * {@link #calculate} đánh dấu thiếu giá thay vì để ship = 0 âm thầm — ship của xưởng này giờ hoàn
   * toàn theo cân, một số 0 im lặng sẽ làm package "khớp" bằng số sai.
   */
  @Override
  protected Map<String, BigDecimal[]> shippingPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new LinkedHashMap<>();
    Map<String, List<SupplierCostLine>> byShipment = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      if (line.variantId() != null) {
        byShipment.computeIfAbsent(line.shipmentKey(), k -> new ArrayList<>()).add(line);
      }
    }
    byShipment.forEach((shipmentKey, group) -> putShipmentPrice(group, prices, pairs));
    return pairs;
  }

  /** Giá của 1 shipment: gán cho dòng đầu, các dòng còn lại 0 để không thu hai lần. */
  private void putShipmentPrice(
      List<SupplierCostLine> group, SupplierPriceLookup prices, Map<String, BigDecimal[]> pairs) {
    BigDecimal price = shipmentPrice(group, prices);
    if (price == null) {
      return; // thiếu cân / nước chưa có giá → calculate() đánh dấu thiếu giá
    }
    for (int i = 0; i < group.size(); i++) {
      BigDecimal first = i == 0 ? price : BigDecimal.ZERO;
      pairs.put(group.get(i).lineKey(), new BigDecimal[] {first, BigDecimal.ZERO});
    }
  }

  /** Giá ship của cả kiện; null = không tra được. */
  private BigDecimal shipmentPrice(List<SupplierCostLine> group, SupplierPriceLookup prices) {
    BigDecimal gram = totalGram(group, prices);
    if (gram == null) {
      return null;
    }
    SupplierCostLine head = group.get(0);
    NavigableMap<Integer, BigDecimal> tiers = tiersOf(group, head, prices);
    if (tiers.isEmpty()) {
      return null;
    }
    Map.Entry<Integer, BigDecimal> tier = tiers.ceilingEntry(gramCeil(gram));
    return tier != null ? tier.getValue() : tiers.lastEntry().getValue();
  }

  /** Bậc cân của nước nhận: thử nhóm riêng của kiện trước, không có thì về nhóm {@code ALL}. */
  private NavigableMap<Integer, BigDecimal> tiersOf(
      List<SupplierCostLine> group, SupplierCostLine head, SupplierPriceLookup prices) {
    String workshop = shipTableWorkshop();
    NavigableMap<Integer, BigDecimal> byGroup =
        prices.weightShipTiers(workshop, head.country(), productGroupOf(group), head.priceAt());
    if (!byGroup.isEmpty()) {
      return byGroup;
    }
    return prices.weightShipTiers(workshop, head.country(), GROUP_ALL, head.priceAt());
  }

  /**
   * Nhóm sản phẩm của cả KIỆN: chỉ kiện toàn poster mới ăn giá poster, kiện trộn poster với hàng
   * khác thì tính theo {@code OTHER_PRODUCTS} — xưởng gộp một kiện thì thu một giá, và nhóm "hàng
   * khác" là nhóm bao trùm.
   *
   * <p>Nhận poster theo SHORTCODE (dòng đối soát có sẵn shortcode, không có tên sản phẩm). Với
   * xưởng này hai cách trùng khớp: 6 product poster đều có {@code POSTER} trong shortcode lẫn tên
   * ({@code EUPOSTER_L/P/S}, {@code UKPOSTER_L/P/S}).
   */
  private static String productGroupOf(List<SupplierCostLine> group) {
    boolean allPoster = group.stream().allMatch(RockySupplierCostCalculator::isPoster);
    return allPoster ? GROUP_POSTER : GROUP_OTHER;
  }

  private static boolean isPoster(SupplierCostLine line) {
    String shortcode = line.productShortcode();
    return shortcode != null && shortcode.toUpperCase(Locale.ROOT).contains(POSTER_MARK);
  }

  /**
   * Cân cả kiện = tổng {@code Weight (gram) × qty}. null nếu có dòng xưởng không khai cân — không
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

  /** Gram làm tròn LÊN số nguyên để so bậc: 249.4g đã phải vượt bậc 249g. */
  private static int gramCeil(BigDecimal gram) {
    return gram.setScale(0, RoundingMode.CEILING).intValueExact();
  }

  /**
   * Chạy công thức chuẩn rồi đánh dấu THIẾU GIÁ cho dòng không tra được giá ship (nước chưa có
   * trong bảng bậc cân, hoặc xưởng chưa khai cân sản phẩm).
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    Map<String, BigDecimal[]> pairs = shippingPairs(orderLines, prices);
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    for (SupplierCostLineResult row : rows) {
      boolean missingShip = row.priced() && !pairs.containsKey(row.lineKey());
      out.add(
          missingShip
              ? SupplierCostLineResult.missing(
                  row.lineKey(),
                  "chưa tra được giá ship theo cân (nước chưa có bảng bậc, hoặc thiếu Weight)")
              : row);
    }
    return out;
  }

  /**
   * Thuế CHỈ thu cho đơn ship vào BA LAN, theo đúng thuế suất trong DB ({@code eu_tax_rates.PL} =
   * 23%); mọi nước khác — kể cả EU và UK — đều 0.
   *
   * <p>Công thức lấy nguyên của {@link SupplierTaxPolicy} (soi gương đối soát doanh thu). Kiểm trên
   * invoice thật: {@code (base 4.72 + ship 4.38) × 23% = 2.09}, khớp đúng cột thuế của invoice.
   *
   * <p>Vì sao gate theo NƯỚC chứ không dùng nhánh EU của công thức chuẩn: xưởng ở EU nên nhánh đó
   * sẽ thu VAT cho MỌI đơn EU, trong khi thực tế xưởng chỉ thu ở Ba Lan.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    if (!taxInfo.shipTo(TAX_COUNTRY)) {
      return SupplierTaxAmount.zero();
    }
    return SupplierTaxPolicy.taxOf(taxInfo, line.tax(), base, ship);
  }
}
