package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng MATTERHORN (TSC) — dùng nguyên công thức chuẩn ({@link
 * StandardSupplierCostCalculator}).
 *
 * <p>KHÔNG thu VAT/IOSS (xưởng US — xem {@link #vatCollectedByWorkshop}), chỉ thu thuế nhập khẩu
 * của SKU có cấu hình.
 *
 * <p>Dữ kiện riêng của xưởng này, chỉ là DỮ LIỆU chứ không phải nhánh code: bảng giá KHÔNG khai giá
 * ship nên mọi dòng ra ship 0, và chưa khai ProActive nên khoản đó cũng 0. Xưởng khai thêm là tự
 * tính, không phải sửa gì ở đây.
 */
@Component
public class MatterhornSupplierCostCalculator extends StandardSupplierCostCalculator {

  public static final String TAG = "Matterhorn";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Xưởng ở US nên KHÔNG thu VAT/IOSS: đơn EU của xưởng ngoài EU rơi vào nhánh IOSS — khoản đó
   * người mua trả rồi nộp cho EU thay SELLER, không phải tiền trả xưởng. Vẫn thu THUẾ NHẬP KHẨU của
   * SKU có cấu hình.
   */
  @Override
  protected boolean vatCollectedByWorkshop() {
    return false;
  }
}
