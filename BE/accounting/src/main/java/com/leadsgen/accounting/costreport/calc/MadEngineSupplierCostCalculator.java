package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng MAD ENGINE — tag bảng giá là {@code Grand} (gom mọi MadEngine con: Ens / Maradona /
 * Embroidery / TTS / KY / Licensing), xem {@code FactorySupResolver}. Dùng nguyên công thức chuẩn
 * ({@link StandardSupplierCostCalculator}) — khuôn bảng giá giống Matterhorn.
 *
 * <p>Cố ý KHÔNG kế thừa {@link MatterhornSupplierCostCalculator}: hai xưởng độc lập nhau, xưởng kia
 * đổi luật thu thì không được kéo theo xưởng này (cùng lý do {@link GearmentSupplierCostCalculator}
 * không kế thừa Swift POD).
 *
 * <p>Dữ kiện riêng của xưởng này chỉ là DỮ LIỆU chứ không phải nhánh code: bảng giá KHÔNG khai giá
 * ship nên mọi dòng ra ship 0, và chưa khai ProActive nên khoản đó cũng 0. Xưởng khai thêm là tự
 * tính, không phải sửa gì ở đây.
 */
@Component
public class MadEngineSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "MadEngine". */
  public static final String TAG = "Grand";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
