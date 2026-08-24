package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng MATTERHORN (TSC).
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank_price + phí in) × qty + priority} — KHÔNG so tier như giá bán.
 *       Giá tra theo ĐỢT hiệu lực ở payment_date của đơn (như doanh thu).
 *   <li><b>Priority</b> thu theo PACKAGE: mỗi package 1 lần phí "first", item sau trong cùng
 *       package ăn "adding" (package 3 quantity → {@code 0.5 + 0.25 + 0.25}). KHÁC đối soát doanh
 *       thu — bên đó Priority tính per-item nên mỗi DÒNG đều ăn "first"; xưởng thu theo kiện giao
 *       nên giá vốn dùng luật package.
 *   <li><b>Ship</b>: Matterhorn không khai giá ship → mọi dòng ra 0. Vẫn chạy đúng luồng tra giá
 *       (SKU nào có giá ship thì tính bình thường) để xưởng khác dùng lại được.
 *   <li><b>Label</b> = phí "Label" (ORDER_WITH_LABEL) thu 1 lần / shipment, CỘNG ProActive nếu
 *       xưởng có giá (hiện chưa có → 0; sau này nạp qua file riêng).
 *   <li><b>Tax</b>: đúng luật thuế của đối soát doanh thu ({@link SupplierTaxPolicy}), base thuế
 *       lấy base + ship của GIÁ VỐN.
 * </ul>
 */
@Component
public class MatterhornSupplierCostCalculator implements SupplierCostCalculator {

  public static final String TAG = "Matterhorn";

  @Override
  public String workshopTag() {
    return TAG;
  }

  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    Map<String, BigDecimal> shipByLine =
        SupplierCostFormulas.allocatePerShipment(orderLines, shippingPairs(orderLines, prices));
    Map<String, BigDecimal> labelByLine =
        SupplierCostFormulas.allocatePerShipment(orderLines, labelPairs(orderLines, prices));
    Map<String, BigDecimal> priorityByLine =
        SupplierCostFormulas.allocatePerPackage(orderLines, priorityPairs(orderLines, prices));

    List<SupplierCostLineResult> out = new ArrayList<>(orderLines.size());
    for (SupplierCostLine line : orderLines) {
      out.add(calculateLine(line, prices, taxInfo, shipByLine, labelByLine, priorityByLine));
    }
    return out;
  }

  private SupplierCostLineResult calculateLine(
      SupplierCostLine line,
      SupplierPriceLookup prices,
      SupplierTaxOrderInfo taxInfo,
      Map<String, BigDecimal> shipByLine,
      Map<String, BigDecimal> labelByLine,
      Map<String, BigDecimal> priorityByLine) {
    if (line.variantId() == null) {
      return SupplierCostLineResult.missing(line.lineKey(), "không tìm thấy variant theo SKU");
    }
    BigDecimal blank = prices.blankPrice(line.variantId(), line.priceAt());
    if (blank == null) {
      return SupplierCostLineResult.missing(line.lineKey(), "chưa có giá trả sup cho variant");
    }
    int qty = line.safeQty();
    BigDecimal printFee = SupplierCostFormulas.printFee(line, prices);
    // Priority thu theo PACKAGE (không theo dòng): phí "first" 1 lần/package, item sau ăn "adding".
    BigDecimal priority = priorityByLine.getOrDefault(line.lineKey(), BigDecimal.ZERO);
    BigDecimal base = blank.add(printFee).multiply(BigDecimal.valueOf(qty)).add(priority);

    // Matterhorn không có giá ship → allocate không sinh dòng nào → 0.
    BigDecimal ship = shipByLine.getOrDefault(line.lineKey(), BigDecimal.ZERO);
    // ProActive gộp vào label (xưởng có giá mới khác 0) — thu theo item như dịch vụ khác.
    BigDecimal proactive =
        line.services().proactiveTracking()
            ? SupplierCostFormulas.addonPerItem(line, prices, SupplierFeeTypes.PROACTIVE_TRACKING)
            : BigDecimal.ZERO;
    BigDecimal label = labelByLine.getOrDefault(line.lineKey(), BigDecimal.ZERO).add(proactive);

    // Thuế: ĐÚNG luật của đối soát doanh thu, chỉ thay base/ship bằng số của giá vốn.
    SupplierTaxAmount tax = SupplierTaxPolicy.taxOf(taxInfo, line.tax(), base, ship);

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

  /** [first, adding] giá ship của các dòng tra được giá; dòng khác không có mặt → phí 0. */
  private static Map<String, BigDecimal[]> shippingPairs(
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
  private static Map<String, BigDecimal[]> priorityPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new HashMap<>();
    for (SupplierCostLine line : lines) {
      if (!line.services().priority() || line.variantId() == null) {
        continue;
      }
      BigDecimal[] pair = prices.addon(line.variantId(), SupplierFeeTypes.PRIORITY, line.priceAt());
      if (pair != null) {
        pairs.put(
            line.lineKey(),
            new BigDecimal[] {SupplierCostFormulas.nz(pair[0]), SupplierCostFormulas.nz(pair[1])});
      }
    }
    return pairs;
  }

  /** [first, adding] phí label — chỉ dòng report bật "Order with Label" và xưởng có khai giá. */
  private static Map<String, BigDecimal[]> labelPairs(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = new HashMap<>();
    for (SupplierCostLine line : lines) {
      if (!line.services().orderWithLabel() || line.variantId() == null) {
        continue;
      }
      BigDecimal[] pair =
          prices.addon(line.variantId(), SupplierFeeTypes.ORDER_WITH_LABEL, line.priceAt());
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
