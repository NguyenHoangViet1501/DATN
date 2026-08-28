package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng ZION (AnPrints) — tag bảng giá {@code Zion} (2 location: AnPrints, AnPrints TTS).
 * Dùng nguyên luật của {@link StandardNoTaxSupplierCostCalculator}: base ra base, ship ra ship,
 * label ra label, KHÔNG thuế.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá khai {@code FRONT/BACK PRINT
 *       = 2.50} và {@code SLEEVE_PRINT = 2.00}.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Bảng giá khai {@code
 *       STANDARD} và {@code EXPRESS} cho zone {@code US}; method/zone khác tra không ra và thành 0.
 *   <li><b>Label</b> = giá label của SKU order-with-label ({@code 0.40} từ 01/07, {@code 0.35} từ
 *       15/07 — adding 0.00), thu 1 lần / package, ở ĐÚNG cột label.
 *   <li><b>Tax</b> = 0: xưởng ở Mỹ nên không VAT/IOSS, và nghiệp vụ chốt KHÔNG thu thuế nhập khẩu
 *       cho xưởng này.
 * </ul>
 *
 * <p><b>Đối soát:</b> file invoice của xưởng CHỈ có cột {@code Total amount}, không tách
 * base/ship/label/tax. Tầng đối soát tự nhận ca này và chỉ so cột TỔNG (4 chênh lệch cột để trống),
 * số tự tính từng cột vẫn hiển thị đầy đủ — xem {@code SupplierCostPackageRecalculator}. Không cần
 * gì riêng ở calculator.
 */
@Component
public class ZionSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "AnPrints". */
  public static final String TAG = "Zion";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
