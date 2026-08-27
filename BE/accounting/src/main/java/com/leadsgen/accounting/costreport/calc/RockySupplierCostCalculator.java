package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng ROCKY (Print Logistics) — dùng nguyên công thức chuẩn ({@link
 * StandardSupplierCostCalculator}): base ra base, ship ra ship, label ra label.
 *
 * <p><b>Chung một bảng giá cho cả Rocky và Rocky UK</b>: file trả sup khai cả 2 nhãn ở cột Location
 * và luật thu y nhau, nên 2 tag dùng CÙNG công thức — xem {@link RockyUkSupplierCostCalculator}.
 *
 * <p>Dữ kiện riêng của xưởng, chỉ là DỮ LIỆU chứ không phải nhánh code:
 *
 * <ul>
 *   <li><b>Ship theo từng NƯỚC</b> (zone {@code C_PL}, {@code C_DE}, {@code C_AT_IT_NL}…) cho
 *       method STANDARD, cộng zone {@code US}. Nước nào bảng giá không khai thì tra không ra và
 *       thành 0 — đúng luật "nước nào vào nước đó, không có thì 0", không cần nhánh riêng.
 *   <li><b>Label / Priority / ProActive</b>: bảng giá để trống (toàn "Na") nên các khoản đó luôn 0.
 *       Xưởng khai giá là tự tính, không phải sửa gì ở đây.
 * </ul>
 */
@Component
public class RockySupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Print Logistics". */
  public static final String TAG = "Rocky";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * CHƯA tính thuế cho xưởng này — nghiệp vụ chưa chốt, nên cột tax của giá vốn tự tính để 0 thay
   * vì áp luật thuế của đối soát doanh thu (xưởng ở UK/EU nên nhánh VAT sẽ ra số thật, chốt sai còn
   * tệ hơn để trống).
   *
   * <p>Khi có luật thuế của xưởng thì XOÁ override này (dùng lại {@link SupplierTaxPolicy} của công
   * thức chuẩn) hoặc viết luật riêng ở đây.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }
}
