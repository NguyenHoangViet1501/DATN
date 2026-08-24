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
}
