package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Phí NHÃN SHIP cố định của xưởng: thu 1 lần cho MỖI PACKAGE ship trong US bằng một số method nhất
 * định, và KHÔNG thu cho package đã có giá label trong bảng giá (hai khoản loại trừ nhau — "có SKU
 * order-with-label thì lấy đúng giá bảng giá, không tính thêm").
 *
 * <p>Ba xưởng dùng chung khuôn này với tham số khác nhau nên rút phần chung theo Handbook §1.5.2
 * (bản sao thứ 3) thay vì copy tiếp. Mỗi xưởng vẫn tự quyết 3 thứ: SỐ TIỀN, METHOD nào bị thu, và
 * khoản đó rơi vào CỘT nào:
 *
 * <ul>
 *   <li>{@link HeliaSupplierCostCalculator}: 0.50 · STANDARD/EXPRESS · cột LABEL
 *   <li>{@link BryceSupplierCostCalculator}: 0.50 · STANDARD/EXPRESS · cột BASE
 *   <li>{@link BrevaSupplierCostCalculator}: 0.30 · ECONOMY/STANDARD/EXPRESS · cột LABEL
 * </ul>
 */
public final class SupplierUsPackageFee {

  private SupplierUsPackageFee() {}

  /**
   * {@code fee} thu 1 lần cho MỖI package ship trong US bằng {@code methods} — gắn vào dòng đầu
   * tiên của package (dòng phải tra được variant, vì dòng thiếu giá bị đánh dấu missing và mọi
   * khoản = 0).
   *
   * <p>"Trong US" xét theo ZONE của xưởng: {@code US} (48 bang đất liền) và {@code US_STATE} (nhóm
   * bang/territory rời) đều là đơn US nên đều thu — không phân biệt bang.
   *
   * <p>Thu ĐỘC LẬP với việc bảng giá có giá SHIP hay không: method mà xưởng không khai giá ship
   * (ship = 0) vẫn phải thu phí nhãn, và method có giá ship thì thu CẢ hai.
   *
   * @param excluded package KHÔNG thu (thường là package đã có giá label — xem {@link #packagesOf})
   */
  public static Map<String, BigDecimal> perPackage(
      List<SupplierCostLine> lines,
      SupplierPriceLookup prices,
      Set<ShippingMethod> methods,
      BigDecimal fee,
      Set<String> excluded) {
    Map<String, BigDecimal> out = new HashMap<>();
    Set<String> charged = new HashSet<>();
    for (SupplierCostLine line : lines) {
      String packageKey = packageKey(line);
      if (excluded.contains(packageKey) || !charges(line, prices, methods)) {
        continue;
      }
      if (charged.add(packageKey)) {
        out.put(line.lineKey(), fee);
      }
    }
    return out;
  }

  /** Package của các dòng có lineKey trong {@code lineKeys} (vd các dòng có giá label). */
  public static Set<String> packagesOf(List<SupplierCostLine> lines, Set<String> lineKeys) {
    Set<String> out = new HashSet<>();
    for (SupplierCostLine line : lines) {
      if (lineKeys.contains(line.lineKey())) {
        out.add(packageKey(line));
      }
    }
    return out;
  }

  /** Khoá package — CÙNG khoá mà {@link SupplierCostFormulas#allocatePerPackage} dùng. */
  public static String packageKey(SupplierCostLine line) {
    return line.orderId() + "|" + line.packageId();
  }

  private static boolean charges(
      SupplierCostLine line, SupplierPriceLookup prices, Set<ShippingMethod> methods) {
    if (line.variantId() == null || !methods.contains(line.shippingMethod())) {
      return false;
    }
    String zone = prices.zone(line.variantId(), line.locationId(), line.country(), line.addState());
    return ShippingZones.US.equals(zone) || ShippingZones.US_STATE.equals(zone);
  }
}
