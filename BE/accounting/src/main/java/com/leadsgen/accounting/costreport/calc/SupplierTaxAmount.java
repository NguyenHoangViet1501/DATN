package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;

/**
 * Thuế của 1 dòng, tách 2 phần như bên doanh thu: VAT/IOSS tính theo rate và thuế nhập khẩu cộng
 * thẳng.
 */
public record SupplierTaxAmount(BigDecimal vat, BigDecimal surcharge, BigDecimal total) {

  public static SupplierTaxAmount zero() {
    return new SupplierTaxAmount(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
  }

  /**
   * CHỈ thuế nhập khẩu, KHÔNG VAT/IOSS — dùng cho xưởng không thu VAT hộ: VAT/IOSS là khoản thu của
   * người mua rồi nộp cho cơ quan thuế thay SELLER, không phải tiền trả xưởng; còn thuế nhập khẩu
   * là chi phí thật của lô hàng nên vẫn phải trả.
   */
  public static SupplierTaxAmount surchargeOnly(BigDecimal surcharge) {
    BigDecimal amount = surcharge == null ? BigDecimal.ZERO : surcharge;
    return new SupplierTaxAmount(BigDecimal.ZERO, amount, amount);
  }
}
