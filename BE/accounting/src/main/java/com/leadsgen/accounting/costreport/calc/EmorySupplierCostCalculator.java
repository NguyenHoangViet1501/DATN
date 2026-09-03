package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng EMORY (RVPrint) — tag bảng giá {@code Emory} (1 location). Dùng NGUYÊN công thức
 * chuẩn ({@link StandardSupplierCostCalculator}): base ra base, ship ra ship, label ra label.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty + priority}.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Bảng giá chỉ khai
 *       {@code STANDARD × US} (53 variant) nên method/zone khác tra không ra và thành 0 — không cần
 *       nhánh riêng.
 *   <li><b>Label</b> = giá label của SKU order-with-label, thu 1 lần / package, ở ĐÚNG cột label
 *       (không cộng vào base hay ship) — xem {@link #labelByLine}.
 *   <li><b>Tax</b> = CHỈ sale tax của Mỹ theo bang: {@code thuế suất × (base + ship)}, thuế suất
 *       đọc từ cột {@code S_PARTNER_TAX_SNAPSHOT} của report. Không VAT/IOSS, không thuế nhập khẩu
 *       — xem {@link #taxOf}.
 * </ul>
 *
 * <p>Bảng giá tách hẳn 2 nhóm nên không variant nào có cả hai loại giá: 51 variant category "Order
 * With Label" chỉ có giá label (ship ra 0), 53 variant "Decoration" chỉ có giá ship.
 */
@Component
public class EmorySupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "RVPrint". */
  public static final String TAG = "Emory";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Cột label = giá label của SKU order-with-label theo bảng giá ({@code 0.60 / 0.00} → đúng "0.60
   * một lần mỗi package"), KHÔNG phụ phí mỗi item.
   *
   * <p>Nhận biết SKU order-with-label bằng bảng giá chứ không bằng cờ addon của report — xem {@link
   * #labelPriceByPackage}.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return labelPriceByPackage(lines, prices);
  }

  /**
   * Thuế của dòng = <b>SALE TAX</b> {@code = thuế suất × (base + ship)} — thuế suất lấy từ cột
   * {@code S_PARTNER_TAX_SNAPSHOT} của report (xem {@code PartnerSaleTaxSnapshot}), và nhân trên
   * base/ship của GIÁ VỐN TỰ TÍNH chứ không lấy {@code amount} có sẵn trong snapshot.
   *
   * <p>Đối chiếu số thật của xưởng: đơn A35944-CT-5781567 ship vào bang NY, snapshot khai {@code
   * value = 0.0854 · base = PRODUCT_PLUS_SHIP}; số xưởng {@code (22.66 + 14.06) × 0.0854 = 3.14} —
   * đúng cột {@code SUP_TAX_COST} của report.
   *
   * <p>Dòng không có snapshot (đa số đơn — chỉ một số bang có sale tax) → thuế 0.
   *
   * <p>KHÔNG thu VAT/IOSS (khoản đó thu hộ seller) và KHÔNG thu thuế nhập khẩu, kể cả khoản tầng
   * điều phối đã gắn vào {@code line.tax().surcharge()}.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    BigDecimal rate = line.tax().saleTaxRate();
    if (rate == null) {
      return SupplierTaxAmount.zero();
    }
    BigDecimal saleTax = rate.multiply(base.add(ship)).setScale(2, RoundingMode.HALF_UP);
    return new SupplierTaxAmount(saleTax, BigDecimal.ZERO, saleTax);
  }
}
