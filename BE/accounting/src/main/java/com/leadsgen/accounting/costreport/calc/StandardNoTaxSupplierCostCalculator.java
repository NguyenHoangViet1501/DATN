package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Lớp cha cho các xưởng dùng NGUYÊN công thức chuẩn và KHÔNG tính thuế: base ra base, ship ra ship,
 * label ra label.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty} — nhánh chuẩn.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment; không khai giá → 0.
 *   <li><b>Label</b> = giá label của SKU order-with-label, thu 1 lần / PACKAGE, ở ĐÚNG cột label.
 *       Nhận biết SKU order-with-label bằng BẢNG GIÁ chứ không bằng cờ addon của report — report
 *       của các xưởng này không bật cờ nên dựa vào cờ thì khoản đó luôn 0.
 *   <li><b>Tax</b> = 0. Dùng cho xưởng ở Mỹ (không VAT/IOSS — khoản đó thu hộ seller) và cho xưởng
 *       mà nghiệp vụ đã chốt không thu thuế nhập khẩu, kể cả khoản tầng điều phối đã gắn vào {@code
 *       line.tax().surcharge()}.
 * </ul>
 *
 * <p>Xưởng con chỉ cần khai {@link #workshopTag()} + ghi chú số thật của bảng giá mình. Xưởng nào
 * lệch một khoản (vd có thuế, hoặc label cộng vào ship) thì KHÔNG kế thừa lớp này mà extend {@link
 * StandardSupplierCostCalculator} rồi override đúng khoản lệch.
 *
 * <p>Rút ra khi có xưởng thứ BA cùng luật (Snapfox, Zion, Champy) — handbook §1.5.2.
 */
public abstract class StandardNoTaxSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Cột label = giá label theo bảng giá, thu 1 lần / package (không × qty). */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return labelPriceByPackage(lines, prices);
  }

  /** Không thu thuế — xem javadoc lớp. */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }
}
