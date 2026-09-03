package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Công thức giá vốn CHUẨN — dùng cho xưởng khai giá theo template bảng giá trả sup thông thường
 * (blank price + phí in + dịch vụ thêm + giá ship theo method × zone). Xưởng nào đúng khuôn này thì
 * chỉ cần một subclass khai {@link #workshopTag()}.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank_price + phí in) × qty + priority} — KHÔNG so tier như giá bán.
 *       Giá tra theo ĐỢT hiệu lực ở payment_date của đơn (như doanh thu).
 *   <li><b>Priority</b> thu theo PACKAGE: mỗi package 1 lần phí "first", item sau trong cùng
 *       package ăn "adding" (package 3 quantity → {@code 0.5 + 0.25 + 0.25}). KHÁC đối soát doanh
 *       thu — bên đó Priority tính per-item nên mỗi DÒNG đều ăn "first"; xưởng thu theo kiện giao
 *       nên giá vốn dùng luật package. Xưởng xếp khoản này sang cột label thì override {@link
 *       #priorityInLabel}.
 *   <li><b>Ship</b> = giá [first, adding] theo method × zone, thu 1 lần / shipment. Xưởng KHÔNG
 *       khai giá ship (vd Matterhorn) → tra không ra, mọi dòng thành 0 — không cần nhánh riêng.
 *   <li><b>Label</b> = phí "Label" (ORDER_WITH_LABEL) thu 1 lần / shipment, CỘNG ProActive nếu
 *       xưởng có giá.
 *   <li><b>Tax</b> = đúng luật thuế của đối soát doanh thu ({@link SupplierTaxPolicy}), base thuế
 *       lấy base + ship của GIÁ VỐN. Thuế NHẬP KHẨU do {@link SupplierImportTaxFormula} tính ở tầng
 *       điều phối rồi gắn vào dòng, nên subclass không phải làm gì thêm. Xưởng KHÔNG chịu thuế thì
 *       override {@link #taxOf}.
 * </ul>
 *
 * <p>KHÔNG phải bean: {@link SupplierCostCalculatorRegistry} chỉ gom các subclass có
 * {@code @Component}, nên xưởng chưa được khai báo vẫn ra "chưa hỗ trợ" chứ không bị tính bừa bằng
 * công thức này.
 *
 * <p>Xưởng lệch khuôn (cách tính phí in khác, phụ phí riêng…) thì override {@link #calculate} trong
 * subclass của mình thay vì nhồi if-else vào đây.
 */
public abstract class StandardSupplierCostCalculator implements SupplierCostCalculator {

  /** Các khoản đã phân bổ sẵn cho từng dòng của đơn (gom lại để không vượt ngưỡng tham số §1.9). */
  private record Allocations(
      Map<String, BigDecimal> ship,
      Map<String, BigDecimal> label,
      Map<String, BigDecimal> priority,
      Map<String, BigDecimal> proactive) {}

  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    Allocations alloc =
        new Allocations(
            SupplierCostFormulas.allocatePerShipment(orderLines, shippingPairs(orderLines, prices)),
            labelByLine(orderLines, prices),
            SupplierCostFormulas.allocatePerPackage(orderLines, priorityPairs(orderLines, prices)),
            proactiveByLine(orderLines, prices));

    List<SupplierCostLineResult> out = new ArrayList<>(orderLines.size());
    for (SupplierCostLine line : orderLines) {
      out.add(calculateLine(line, prices, taxInfo, alloc));
    }
    return out;
  }

  private SupplierCostLineResult calculateLine(
      SupplierCostLine line,
      SupplierPriceLookup prices,
      SupplierTaxOrderInfo taxInfo,
      Allocations alloc) {
    if (line.variantId() == null) {
      return SupplierCostLineResult.missing(line.lineKey(), "không tìm thấy variant theo SKU");
    }
    BigDecimal blank = prices.blankPrice(line.variantId(), line.priceAt());
    if (blank == null) {
      return SupplierCostLineResult.missing(line.lineKey(), "chưa có giá trả sup cho variant");
    }
    int qty = line.safeQty();
    BigDecimal printFee = printFeeOf(line, prices);
    // Priority thu theo PACKAGE (không theo dòng): phí "first" 1 lần/package, item sau ăn "adding".
    BigDecimal priority = alloc.priority().getOrDefault(line.lineKey(), BigDecimal.ZERO);
    // Cột chứa khoản priority do xưởng quyết (xem priorityInLabel) — dù nằm ở cột nào thì tổng
    // của dòng cũng không đổi, và cột breakdown priorityFee vẫn luôn báo đúng số.
    boolean priorityToLabel = priorityInLabel();
    BigDecimal basePriority = priorityToLabel ? BigDecimal.ZERO : priority;
    BigDecimal base = blank.add(printFee).multiply(BigDecimal.valueOf(qty)).add(basePriority);

    // Xưởng không khai giá ship → allocate không sinh dòng nào → 0.
    BigDecimal ship = alloc.ship().getOrDefault(line.lineKey(), BigDecimal.ZERO);
    // ProActive gộp vào label — cách thu do subclass quyết (xem proactiveByLine).
    BigDecimal proactive = alloc.proactive().getOrDefault(line.lineKey(), BigDecimal.ZERO);
    BigDecimal label =
        alloc
            .label()
            .getOrDefault(line.lineKey(), BigDecimal.ZERO)
            .add(proactive)
            .add(priorityToLabel ? priority : BigDecimal.ZERO);

    SupplierTaxAmount tax = taxOf(taxInfo, line, base, ship);

    BigDecimal total = base.add(ship).add(label).add(tax.total());
    return new SupplierCostLineResult(
        line.lineKey(),
        true,
        null,
        scale2(base),
        scale2(printFee),
        scale2(priority),
        scale2(ship),
        scale2(label),
        scale2(proactive),
        scale2(tax.total()),
        scale2(total));
  }

  /**
   * Phí in của MỘT sản phẩm (chưa nhân qty). Mặc định: mỗi mặt in nhân đúng loại phí theo VỊ TRÍ
   * mặt — front/back/sleeve ({@link SupplierCostFormulas#printFee}).
   *
   * <p>Xưởng khai giá theo THỨ TỰ mặt ("1st Print Price" / "2nd Print Price") chứ không theo vị trí
   * thì override — xem {@link BrevaSupplierCostCalculator}.
   */
  protected BigDecimal printFeeOf(SupplierCostLine line, SupplierPriceLookup prices) {
    return SupplierCostFormulas.printFee(line, prices);
  }

  /**
   * Phí Priority nằm ở cột LABEL thay vì cột BASE? Mặc định {@code false} — priority là một phần
   * của base như công thức {@code (blank + print) × qty + priority}.
   *
   * <p>Xưởng nào hoá đơn xếp priority sang cột label thì override trả {@code true} — xem {@link
   * SwiftPodSupplierCostCalculator}. Đổi cột KHÔNG đổi tổng của dòng; cột breakdown {@code
   * priorityFee} vẫn báo đúng số ở cả hai cách.
   */
  protected boolean priorityInLabel() {
    return false;
  }

  /**
   * Thuế của 1 dòng. Mặc định: ĐÚNG luật của đối soát doanh thu, chỉ thay base/ship bằng số của giá
   * vốn ({@link SupplierTaxPolicy}). Thuế nhập khẩu đã được gắn vào {@code line.tax().surcharge()}
   * ở tầng điều phối nên chỉ cần đọc ra.
   *
   * <p>Xưởng KHÔNG chịu thuế thì override trả {@link SupplierTaxAmount#zero()} — xem {@link
   * SwiftPodSupplierCostCalculator}.
   */
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return vatCollectedByWorkshop()
        ? SupplierTaxPolicy.taxOf(taxInfo, line.tax(), base, ship)
        : SupplierTaxAmount.surchargeOnly(line.tax().surcharge());
  }

  /**
   * Xưởng có thu VAT/IOSS hộ không? Mặc định {@code true} — dùng nguyên luật của đối soát doanh
   * thu.
   *
   * <p>Trả {@code false} cho xưởng chỉ phải trả THUẾ NHẬP KHẨU: VAT/IOSS là khoản thu của người mua
   * rồi nộp cho cơ quan thuế thay SELLER, không phải tiền trả xưởng — xưởng ở US ship vào EU thì
   * khoản đó là IOSS của seller. Xem {@link MatterhornSupplierCostCalculator}, {@link
   * MadEngineSupplierCostCalculator}, {@link GearLaunchSupplierCostCalculator}.
   *
   * <p>Xưởng KHÔNG chịu khoản thuế nào (kể cả nhập khẩu) thì override thẳng {@link #taxOf} trả
   * {@link SupplierTaxAmount#zero()} — xem {@link SwiftPodSupplierCostCalculator}.
   */
  protected boolean vatCollectedByWorkshop() {
    return true;
  }

  /** [first, adding] giá ship của các dòng tra được giá; dòng khác không có mặt → phí 0. */
  protected Map<String, BigDecimal[]> shippingPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      BigDecimal[] pair = SupplierCostFormulas.shippingPair(line, prices);
      if (pair != null) {
        pairs.put(line.lineKey(), pair);
      }
    }
    return pairs;
  }

  /** [first, adding] phí Priority — chỉ dòng report bật Priority và xưởng có khai giá. */
  protected Map<String, BigDecimal[]> priorityPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return addonPairs(lines, prices, SupplierFeeTypes.PRIORITY, l -> l.services().priority());
  }

  /**
   * Phí label của từng dòng. Mặc định: chỉ dòng REPORT bật "Order with Label" và xưởng có khai giá,
   * thu 1 lần / SHIPMENT.
   *
   * <p>Xưởng có luật khác (nhãn nằm ở chính SKU, thu theo package, có phụ phí mỗi item…) thì
   * override — xem {@link SwiftPodSupplierCostCalculator}.
   */
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs =
        addonPairs(
            lines, prices, SupplierFeeTypes.ORDER_WITH_LABEL, l -> l.services().orderWithLabel());
    return SupplierCostFormulas.allocatePerShipment(lines, pairs);
  }

  /**
   * ProActive Tracking của từng dòng (khoản này gộp vào cột label). Mặc định: thu THEO ITEM theo
   * giá xưởng khai — {@code first + adding × (qty−1)}; xưởng không khai giá → 0.
   *
   * <p>Xưởng thu khác (giá cố định, thu theo package…) thì override.
   */
  protected Map<String, BigDecimal> proactiveByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal> out = new HashMap<>();
    for (SupplierCostLine line : lines) {
      if (line.services().proactiveTracking() && line.variantId() != null) {
        out.put(
            line.lineKey(),
            SupplierCostFormulas.addonPerItem(line, prices, SupplierFeeTypes.PROACTIVE_TRACKING));
      }
    }
    return out;
  }

  /**
   * Các dòng mà BẢNG GIÁ khai giá label ({@code ORDER_WITH_LABEL}) cho variant → [first, adding].
   * Đây là cách nhận biết SKU order-with-label của hầu hết xưởng, KHÔNG dùng cờ addon của report:
   * report của các xưởng có nhóm SKU này không bật cờ đó nên dựa vào cờ thì khoản label luôn 0
   * trong khi xưởng có tính tiền.
   */
  protected static Map<String, BigDecimal[]> labelPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return addonPairs(lines, prices, SupplierFeeTypes.ORDER_WITH_LABEL, line -> true);
  }

  /**
   * Giá label của SKU order-with-label, phân bổ 1 lần / PACKAGE (bảng giá khai adding = 0 nên mỗi
   * package đúng một lần phí "first").
   *
   * <p>Khoản này rơi vào CỘT nào là việc của subclass: cột label (Swift POD, Gearment, Helia,
   * Breva, Snowdon), cột base (Bryce) hay cột ship (Blanca).
   */
  protected static Map<String, BigDecimal> labelPriceByPackage(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return SupplierCostFormulas.allocatePerPackage(lines, labelPairs(lines, prices));
  }

  protected static Map<String, BigDecimal[]> addonPairs(
      List<SupplierCostLine> lines,
      SupplierPriceLookup prices,
      String addonType,
      java.util.function.Predicate<SupplierCostLine> enabled) {
    Map<String, BigDecimal[]> pairs = new HashMap<>();
    for (SupplierCostLine line : lines) {
      if (!enabled.test(line) || line.variantId() == null) {
        continue;
      }
      BigDecimal[] pair = prices.addon(line.variantId(), addonType, line.priceAt());
      if (pair != null) {
        pairs.put(
            line.lineKey(),
            new BigDecimal[] {SupplierCostFormulas.nz(pair[0]), SupplierCostFormulas.nz(pair[1])});
      }
    }
    return pairs;
  }

  private static BigDecimal scale2(BigDecimal v) {
    return v.setScale(2, RoundingMode.HALF_UP);
  }
}
