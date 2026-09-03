package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng BEEFUL VN — tag bảng giá {@code Truong Son} (1 location: Beeful VN). Dùng nguyên
 * luật của {@link StandardNoTaxSupplierCostCalculator}: base ra base, ship ra ship, label ra label,
 * KHÔNG thuế.
 *
 * <p><b>Bảng giá hiện chỉ khai BASE</b> — 333 variant có Blank Price (9.10–33.58), không cột mặt
 * in, không cột ship, không phí label. Nên thực tế ra: {@code base = blank × qty}, còn ship / label
 * / tax đều 0 vì tra bảng giá không ra gì.
 *
 * <p>Cố ý KHÔNG chặn cứng 3 cột kia về 0: chúng bằng 0 vì DỮ LIỆU chưa có, không phải vì luật
 * nghiệp vụ. Xưởng bổ sung cột mặt in hay giá ship vào bảng giá là tính được ngay, không phải sửa
 * code — cùng cách các xưởng khác đang chạy.
 *
 * <p>Không cùng xưởng với {@code Blanca} (Beeful) và {@code Snowdon} (Beeful UK) dù trùng tên
 * thương hiệu: ba tag riêng, ba bảng giá riêng.
 */
@Component
public class TruongSonSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Beeful VN". */
  public static final String TAG = "Truong Son";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
