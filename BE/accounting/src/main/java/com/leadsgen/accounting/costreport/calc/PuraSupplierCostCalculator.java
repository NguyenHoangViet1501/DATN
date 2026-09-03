package com.leadsgen.accounting.costreport.calc;

import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng ONE PRINT (EU) — tag bảng giá {@code Pura} (2 location: One Print, One Print TTS —
 * cùng một xưởng). Dùng nguyên luật của {@link StandardNoTaxSupplierCostCalculator}: base ra base,
 * ship ra ship, label ra label, KHÔNG thuế.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}. Bảng giá khai blank 2.76–14.75, {@code
 *       FRONT/BACK PRINT} 0.49 (đồ trang trí) hoặc 4.00 (áo); cột Sleeve và Neck Label đều "Na".
 *   <li><b>Ship</b> = giá bảng giá theo method × zone, thu 1 lần / shipment. Xưởng khai 3 nhóm nước
 *       EU: {@code C_DE_FR_GB} 4.99, {@code C_AT_BE_DK_ES_IE_IT_SE} 8.49, và nhóm "Rest of EU" 17
 *       nước 10.99. Cột US/WW toàn "Na" nên đơn ngoài EU ra 0.
 *   <li><b>Label</b> = giá label của SKU order-with-label ({@code 0.30 / 0.00}), thu 1 lần /
 *       package, ở ĐÚNG cột label.
 *   <li><b>Tax</b> = 0 theo nghiệp vụ đã chốt, dù xưởng ở EU ({@code locations.eu = 1}) — giống
 *       {@link BlancaSupplierCostCalculator}. Có luật thuế thì bỏ {@code StandardNoTax…} và override
 *       {@code taxOf} riêng.
 * </ul>
 *
 * <p>Bảng giá tách hẳn 2 nhóm nên không variant nào có cả hai loại giá: category "Order with Label"
 * (shortcode đuôi {@code EL}) chỉ có giá label và KHÔNG có giá ship; category "Printed in EU" thì
 * ngược lại.
 */
@Component
public class PuraSupplierCostCalculator extends StandardNoTaxSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "One Print". */
  public static final String TAG = "Pura";

  @Override
  public String workshopTag() {
    return TAG;
  }
}
