package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng GEARLAUNCH — tag bảng giá {@code Spire} (1 location: "GearLaunch"). Dùng NGUYÊN
 * công thức chuẩn ({@link StandardSupplierCostCalculator}): base ra base, ship ra ship, label ra
 * label.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty + priority}.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment (904 variant đều có
 *       khai giá ship); method/zone không khai → 0.
 *   <li><b>Label</b> = phí "Label" theo luật chuẩn, ở CỘT LABEL. Bảng giá hiện KHÔNG khai giá label
 *       cho variant nào nên khoản này ra 0 — xưởng khai thêm là tự tính.
 *   <li><b>KHÔNG thu thuế</b>: cột tax luôn 0 — không VAT/IOSS (xưởng US, khoản đó thu hộ seller)
 *       và nghiệp vụ chốt cũng KHÔNG thu thuế nhập khẩu — xem {@link #taxOf}.
 * </ul>
 */
@Component
public class GearLaunchSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "GearLaunch". */
  public static final String TAG = "Spire";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * GearLaunch KHÔNG thu khoản thuế nào → cột tax luôn 0.
   *
   * <ul>
   *   <li><b>VAT/IOSS</b>: xưởng ở US, khoản này người mua trả rồi nộp cho cơ quan thuế thay
   *       SELLER, không phải tiền trả xưởng.
   *   <li><b>Thuế nhập khẩu</b>: nghiệp vụ chốt xưởng không thu. Cấu hình trong {@code
   *       variant_import_taxes} ({@code 3.00 / package} cho đơn EU, từ 1/7/2026) CỐ Ý giữ nguyên —
   *       đối soát DOANH THU vẫn dùng, chỉ giá vốn là bỏ. Đừng xoá cấu hình để "sửa" chỗ này.
   * </ul>
   *
   * <p>Không chặn ở tầng điều phối vì thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có dòng ở
   * xưởng khác — chặn ở đây thì chỉ dòng của GearLaunch bỏ thuế, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }
}
