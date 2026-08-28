package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng NEVIS (Tshirt and Sons, UK) — tag bảng giá {@code Nevis}. Base ra base, ship ra
 * ship, tax ra tax; xưởng CHƯA có phí label.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá khai blank 0.54–13.07,
 *       {@code FRONT_PRINT} 2.63–4.99, {@code BACK_PRINT} 4.73–4.99, {@code INSIDE_NECK_LABEL} 1.31
 *       (đây là một VÙNG IN ở cổ áo, không phải phí dịch vụ order-with-label).
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Bảng giá chỉ khai zone
 *       {@code C_GB}: {@code STANDARD} 3.91, {@code EXPRESS} 7.05, cột adding để trống nên mỗi
 *       shipment đúng một lần phí. Nước khác tra không ra → 0.
 *   <li><b>Label</b> = 0: bảng giá chưa khai {@code ORDER_WITH_LABEL} nào. Để nguyên nhánh chuẩn
 *       (không override) nên xưởng khai giá label là tính được ngay, không phải sửa code.
 *   <li><b>Tax</b> = VAT UK, CHỈ cho đơn giao vào UK — xem {@link #taxOf}.
 * </ul>
 */
@Component
public class NevisSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Tshirt and Sons". */
  public static final String TAG = "Nevis";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Thuế = VAT UK theo đúng luật của đối soát doanh thu ({@link SupplierTaxPolicy}), base thuế lấy
   * base + ship của giá vốn. Thuế suất GB hiện là {@code 0.20}.
   *
   * <p>Đơn ship vào EU trả 0: công thức chuẩn sẽ đưa đơn EU vào nhánh IOSS (xưởng không thuộc EU)
   * và thu VAT khi report không có số IOSS — khoản IOSS đó thu hộ SELLER, không phải tiền trả
   * xưởng, nên chặn ở đây. Đơn ngoài EU/UK vốn đã 0 ở công thức chuẩn. Giống {@link
   * SnowdonSupplierCostCalculator} — xưởng UK thứ hai nên chưa rút lớp cha (§1.5.2).
   *
   * <p><b>Phụ thuộc cấu hình</b>: luật UK chỉ chạy khi location được đánh dấu thuộc UK ({@code
   * locations.uk} — Tshirt and Sons đang bật). Tắt cờ thì VAT UK ra 0, và đối soát doanh thu cũng
   * vậy vì dùng chung cờ đó.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    if (!taxInfo.shipToUk()) {
      return SupplierTaxAmount.zero();
    }
    return SupplierTaxPolicy.taxOf(taxInfo, line.tax(), base, ship);
  }
}
