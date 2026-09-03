package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng SNOWDON (Beeful UK) — tag bảng giá {@code Snowdon} (2 location: "Beeful UK" và
 * "Beeful UK TTS"). Base tính đúng công thức chuẩn ({@link StandardSupplierCostCalculator}): {@code
 * (blank + phí in các mặt) × qty}.
 *
 * <ul>
 *   <li><b>Ship</b> = nguyên nhánh chuẩn. Bảng giá CHỈ khai giá cho UK nên đơn UK ra số thật, đơn
 *       nước khác tra không ra và thành 0 — không cần nhánh riêng.
 *   <li><b>Label</b> = giá label của SKU order-with-label, thu 1 lần / package, để ở CỘT LABEL
 *       (không cộng vào base hay ship) — xem {@link #labelByLine}.
 *   <li><b>Tax</b> = CHỈ VAT UK: xưởng thuộc UK nên chỉ thu thuế cho đơn ship đến UK, đơn EU và đơn
 *       nước khác đều 0 — xem {@link #taxOf}.
 * </ul>
 */
@Component
public class SnowdonSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Beeful UK". */
  public static final String TAG = "Snowdon";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * CHỈ thu thuế của UK. Đơn ship đến UK thì dùng nguyên luật thuế của đối soát doanh thu ({@link
   * SupplierTaxPolicy}) để hai bên không lệch nhau — gồm cả mốc công thức theo payment_date, seller
   * miễn VAT, và điều kiện "xưởng thuộc UK" từ 10/7/2026.
   *
   * <p>Đơn ship vào EU trả 0: công thức chuẩn sẽ đưa đơn EU vào nhánh IOSS (xưởng không thuộc EU)
   * và thu VAT khi report không có số IOSS — xưởng này nghiệp vụ chốt là KHÔNG thu, nên phải chặn ở
   * đây. Đơn ngoài EU/UK vốn đã 0 ở công thức chuẩn.
   *
   * <p><b>Phụ thuộc cấu hình</b>: từ 10/7/2026 luật UK chỉ tính khi location được đánh dấu thuộc UK
   * ({@code locations.uk}) — cờ này bật theo TAG ở màn hình quản lý xưởng. Chưa bật thì VAT UK ra
   * 0, và đối soát doanh thu cũng vậy vì dùng chung cờ đó.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    if (!taxInfo.shipToUk()) {
      return SupplierTaxAmount.zero();
    }
    return SupplierTaxPolicy.taxOf(taxInfo, line.tax(), base, ship);
  }

  /**
   * Cột label = giá label của SKU order-with-label theo bảng giá, thu 1 lần / PACKAGE. Khoản này ở
   * ĐÚNG cột label, KHÔNG cộng vào base (như Bryce) cũng không sang cột ship (như Blanca).
   *
   * <p>Nhận biết SKU order-with-label bằng bảng giá chứ không bằng cờ addon của report — xem {@link
   * #labelPriceByPackage}. KHÔNG có phụ phí mỗi item (Swift POD thu thêm {@code 0.25 × quantity},
   * xưởng này thì không).
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return labelPriceByPackage(lines, prices);
  }
}
