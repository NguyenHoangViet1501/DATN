package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng CHAMPY. Dùng nguyên luật của {@link StandardNoTaxSupplierCostCalculator}: base ra
 * base, ship ra ship, label ra label, KHÔNG thuế.
 *
 * <p><b>Khoá tra là TÊN LOCATION, không phải tag.</b> Tag {@code China} gom 5 xưởng KHÁC NHAU
 * (Champy, EffiPrint, Xufa, Tayna, TianLong), mỗi xưởng một bảng giá riêng, nên nghiệp vụ coi từng
 * location là một xưởng độc lập. Khai theo tag thì cả 5 sẽ chạy chung công thức này — xem {@code
 * SupplierCostCalculationService#workshopKeyOf} cho cách chọn (tên trước, tag sau). 4 xưởng còn lại
 * chưa có công thức nên đơn của chúng bị đánh dấu "chưa có công thức giá vốn cho xưởng China" chứ
 * KHÔNG tính bừa bằng luật của Champy.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá hiện chỉ khai Blank price
 *       (4.86–8.10) — mọi cột mặt in đều "Na" vì sản phẩm của xưởng là hàng in toàn phần (AOP), giá
 *       phôi đã gồm in. Phí in vẫn chạy qua nhánh chuẩn để xưởng khai thêm là ăn ngay.
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Xưởng ở Trung Quốc nên
 *       khai giá theo KHOẢNG CÁCH: {@code C_CN} 0.00 · nhóm 11 nước châu Á 4.00–6.10 · nhóm 31 nước
 *       EU 6.60–9.70 · {@code US} 6.80–11.90 · {@code C_AU_NZ} 7.80–10.80 · {@code C_CA} 9.20–14.50
 *       · {@code US_STATE} (AK/HI/PR/GU) và {@code WW} 10.40–16.60. Chỉ có method {@code STANDARD};
 *       Economy/Express/Priority Express xưởng để "Na" nên tra không ra và thành 0.
 *   <li><b>Label</b> = giá label của SKU order-with-label, 1 lần / package. Bảng giá chưa khai
 *       khoản này nên hiện ra 0.
 *   <li><b>Tax</b> = 0 theo nghiệp vụ đã chốt.
 * </ul>
 *
 * <p><b>Đối soát:</b> so theo ĐÚNG cột nào file invoice khai, xét từng package chứ không theo xưởng
 * — xem {@code SupplierCostPackageRecalculator}. Không cần gì riêng ở đây.
 */
@Component
public class ChampySupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** TÊN location (locations.name), KHÔNG phải tag — tag của xưởng này là {@code China}. */
  public static final String LOCATION_NAME = "Champy";

  @Override
  public String workshopTag() {
    return LOCATION_NAME;
  }
}
