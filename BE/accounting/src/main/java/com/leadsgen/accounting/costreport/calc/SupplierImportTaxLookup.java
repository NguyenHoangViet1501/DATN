package com.leadsgen.accounting.costreport.calc;

import java.time.LocalDateTime;

/**
 * Cổng tra thuế nhập khẩu (bảng Import Tax) theo variant + mốc thanh toán + vùng đích. Trả {@code
 * null} = variant chưa cấu hình thuế cho vùng/kỳ đó.
 */
@FunctionalInterface
public interface SupplierImportTaxLookup {

  SupplierImportTaxRate rateAt(String variantId, LocalDateTime at, boolean shipToEu);
}
