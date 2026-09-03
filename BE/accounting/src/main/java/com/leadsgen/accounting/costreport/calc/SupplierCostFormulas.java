package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Khối công thức DÙNG CHUNG giữa các xưởng: phí in, phí dịch vụ theo cặp (1st/adding), và phân bổ
 * khoản thu MỘT LẦN cho mỗi shipment (ship, label). Thuần tính toán, không state.
 *
 * <p>Xưởng nào lệch quy tắc thì tự viết lại trong calculator của mình — các hàm ở đây là mặc định,
 * không phải luật bắt buộc.
 */
public final class SupplierCostFormulas {

  private SupplierCostFormulas() {}

  public static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  /**
   * Phí in của 1 sản phẩm = mỗi mặt in nhân đúng loại phí của nó. KHÁC giá bán: giá tier đã gồm 1
   * mặt nên bên bán bỏ mặt đầu, còn blank price là giá PHÔI TRẦN nên mọi mặt in đều tính phí.
   *
   * <p>Xưởng không khai BACK_PRINT/SLEEVE_PRINT riêng → fallback về FRONT_PRINT để không bỏ sót phí
   * (nhiều xưởng để một mức giá chung cho mọi mặt).
   */
  public static BigDecimal printFee(SupplierCostLine line, SupplierPriceLookup prices) {
    String variantId = line.variantId();
    java.time.LocalDateTime at = line.priceAt();
    BigDecimal front = nz(prices.printFee(variantId, SupplierFeeTypes.FRONT_PRINT, at));
    BigDecimal back = prices.printFee(variantId, SupplierFeeTypes.BACK_PRINT, at);
    BigDecimal sleeve = prices.printFee(variantId, SupplierFeeTypes.SLEEVE_PRINT, at);
    BigDecimal backFee = back == null ? front : back;
    BigDecimal sleeveFee = sleeve == null ? front : sleeve;
    SupplierCostSides sides = line.sides();
    return front
        .multiply(BigDecimal.valueOf(sides.front()))
        .add(backFee.multiply(BigDecimal.valueOf(sides.back())))
        .add(sleeveFee.multiply(BigDecimal.valueOf(sides.other())));
  }

  /** Dịch vụ tính theo ITEM: {@code first + adding × (qty − 1)}; không có giá → 0. */
  public static BigDecimal addonPerItem(
      SupplierCostLine line, SupplierPriceLookup prices, String addonType) {
    BigDecimal[] pair = prices.addon(line.variantId(), addonType, line.priceAt());
    if (pair == null) {
      return BigDecimal.ZERO;
    }
    return nz(pair[0]).add(nz(pair[1]).multiply(BigDecimal.valueOf(line.safeQty() - 1)));
  }

  /**
   * Giá ship [first, adding] của 1 dòng; null = không tra được (không có giá ship → xưởng như
   * Matterhorn cho ra 0).
   *
   * <p>Zone nhóm country khai ở cấp tag nhưng giá ship theo từng variant → variant thiếu giá cho
   * zone đó thì fallback WW, giữ nguyên US/US_STATE như bên doanh thu.
   */
  public static BigDecimal[] shippingPair(SupplierCostLine line, SupplierPriceLookup prices) {
    ShippingMethod method = line.shippingMethod();
    if (method == null || line.variantId() == null) {
      return null;
    }
    String zone = prices.zone(line.variantId(), line.locationId(), line.country(), line.addState());
    if (zone == null) {
      return null;
    }
    java.time.LocalDateTime at = line.priceAt();
    BigDecimal[] pair = prices.shipping(line.variantId(), method, zone, at);
    if (pair == null
        && !ShippingZones.US.equals(zone)
        && !ShippingZones.US_STATE.equals(zone)
        && !ShippingZones.WW.equals(zone)) {
      pair = prices.shipping(line.variantId(), method, ShippingZones.WW, at);
    }
    return pair == null ? null : new BigDecimal[] {nz(pair[0]), nz(pair[1])};
  }

  /**
   * Phân bổ một khoản thu THEO SHIPMENT: mỗi shipment chỉ thu phí "first" một lần ở dòng có {@code
   * (first − adding)} lớn nhất ({@code first + adding × (qty−1)}), các dòng còn lại {@code adding ×
   * qty}.
   *
   * <p>Doanh thu chọn dòng "first" theo ship của report; giá vốn KHÔNG có số report để dựa vào nên
   * dùng đúng nhánh fallback của doanh thu (maximize tổng phí) — nhất quán và không phụ thuộc số
   * liệu bên ngoài.
   *
   * @param pairs dòng → [first, adding]; dòng không có trong map = không thu khoản này
   */
  public static Map<String, BigDecimal> allocatePerShipment(
      List<SupplierCostLine> lines, Map<String, BigDecimal[]> pairs) {
    return allocatePerGroup(lines, pairs, SupplierCostLine::shipmentKey);
  }

  /**
   * Phân bổ THEO PACKAGE: mỗi package thu phí "first" một lần, item còn lại TRONG CÙNG package ăn
   * "adding" — package 3 quantity ra {@code first + adding + adding}. Package khác là một lần
   * "first" mới.
   *
   * <p>Khác {@link #allocatePerShipment}: package cùng một shipping_group vẫn tính riêng từng
   * package. Dùng cho dịch vụ xưởng thu theo kiện giao (vd Priority).
   */
  public static Map<String, BigDecimal> allocatePerPackage(
      List<SupplierCostLine> lines, Map<String, BigDecimal[]> pairs) {
    return allocatePerGroup(lines, pairs, line -> line.orderId() + "|" + line.packageId());
  }

  /**
   * Ruột chung của 2 hàm trên: gom dòng theo {@code groupKey} rồi mỗi nhóm thu "first" một lần ở
   * dòng có {@code (first − adding)} lớn nhất, các dòng còn lại {@code adding × qty}.
   */
  private static Map<String, BigDecimal> allocatePerGroup(
      List<SupplierCostLine> lines,
      Map<String, BigDecimal[]> pairs,
      Function<SupplierCostLine, String> groupKey) {
    Map<String, List<SupplierCostLine>> byGroup = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      if (pairs.containsKey(line.lineKey())) {
        byGroup.computeIfAbsent(groupKey.apply(line), k -> new ArrayList<>()).add(line);
      }
    }
    Map<String, BigDecimal> out = new HashMap<>();
    for (List<SupplierCostLine> group : byGroup.values()) {
      SupplierCostLine firstLine = pickFirstLine(group, pairs);
      for (SupplierCostLine line : group) {
        BigDecimal[] pair = pairs.get(line.lineKey());
        BigDecimal first = pair[0];
        BigDecimal adding = pair[1];
        BigDecimal fee =
            line == firstLine
                ? first.add(adding.multiply(BigDecimal.valueOf(line.safeQty() - 1)))
                : adding.multiply(BigDecimal.valueOf(line.safeQty()));
        out.put(line.lineKey(), fee);
      }
    }
    return out;
  }

  private static SupplierCostLine pickFirstLine(
      List<SupplierCostLine> shipment, Map<String, BigDecimal[]> pairs) {
    SupplierCostLine best = null;
    BigDecimal bestDelta = null;
    for (SupplierCostLine line : shipment) {
      BigDecimal[] pair = pairs.get(line.lineKey());
      BigDecimal delta = pair[0].subtract(pair[1]);
      if (bestDelta == null || delta.compareTo(bestDelta) > 0) {
        bestDelta = delta;
        best = line;
      }
    }
    return best;
  }
}
