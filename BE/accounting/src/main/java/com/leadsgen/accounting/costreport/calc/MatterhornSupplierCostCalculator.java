package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng MATTERHORN (TSC) — dùng nguyên công thức chuẩn ({@link
 * StandardSupplierCostCalculator}).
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
}
