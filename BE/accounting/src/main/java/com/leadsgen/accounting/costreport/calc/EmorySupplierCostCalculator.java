package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.shared.tax.UsStateSaleTax;
import java.math.BigDecimal;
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
 *       theo BANG nhận (HI 4.5% · MD 6% · NY 8.54%). Không VAT/IOSS, không thuế nhập khẩu — xem
 *       {@link #taxOf}.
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
   * base/ship của GIÁ VỐN TỰ TÍNH.
   *
   * <p>Suất theo BANG lấy ở {@link UsStateSaleTax} — dùng CHUNG với đối soát doanh thu để hai luồng
   * không thể lệch nhau. Đơn ngoài US hoặc bang không nằm trong 3 bang có thuế → thuế 0.
   *
   * <p>Đối chiếu số thật của xưởng: đơn A35944-CT-5781567 ship vào bang NY — {@code (22.66 + 14.06)
   * × 8.54% = 3.14}, đúng cột {@code SUP_TAX_COST} của report.
   *
   * <p>KHÔNG thu VAT/IOSS (khoản đó thu hộ seller) và KHÔNG thu thuế nhập khẩu, kể cả khoản tầng
   * điều phối đã gắn vào {@code line.tax().surcharge()}.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    BigDecimal saleTax = UsStateSaleTax.taxOf(TAG, line.country(), line.addState(), base, ship);
    return saleTax == null
        ? SupplierTaxAmount.zero()
        : new SupplierTaxAmount(saleTax, BigDecimal.ZERO, saleTax);
  }
}
