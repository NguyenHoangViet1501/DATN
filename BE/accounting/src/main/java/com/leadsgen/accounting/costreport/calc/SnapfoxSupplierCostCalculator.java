package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng SNAPFOX — tag bảng giá {@code Sierra} (2 location: Snapfox, Snapfox TTS). Dùng
 * nguyên luật của {@link StandardNoTaxSupplierCostCalculator}: base ra base, ship ra ship, label ra
 * label, KHÔNG thuế.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá xưởng khai thêm vùng in
 *       riêng (Pouch Pocket, Hood) và phụ phí {@code SURCHARGE_*_OVERSIZE} — các khoản đó ĐÃ LƯU
 *       nhưng CHƯA vào công thức: report chỉ cho biết SỐ LƯỢNG mặt in phụ, không cho biết tên vùng
 *       nên không biết mặt nào ăn giá nào. Phí in vẫn theo nhánh chuẩn Front/Back/Sleeve.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Bảng giá chỉ khai
 *       {@code PRIORITY_EXPRESS × US} (42/102 dòng, 25–55 + 2.75/4.99); cột WW để "Na" hết nên
 *       method/zone khác tra không ra và thành 0 — không cần nhánh riêng.
 *   <li><b>Label</b> = giá label của SKU order-with-label, thu 1 lần / package, ở ĐÚNG cột label.
 *       Bảng giá hiện khai {@code 0.00} nên cột này ra 0, nhưng vẫn đi qua bảng giá để xưởng sửa
 *       giá là ăn ngay.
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
public class SnapfoxSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Snapfox". */
  public static final String TAG = "Sierra";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
