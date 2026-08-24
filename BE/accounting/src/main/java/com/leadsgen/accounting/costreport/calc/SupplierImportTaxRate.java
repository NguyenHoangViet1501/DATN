package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;

/**
 * Thuế nhập khẩu của 1 variant tại 1 mốc thời gian, theo vùng đích.
 *
 * @param calcType {@code quantity} = rate × qty mỗi dòng; khác (mặc định {@code package}) = thu 1
 *     lần cho mỗi package
 */
public record SupplierImportTaxRate(BigDecimal rate, String calcType) {}
