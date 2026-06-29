package com.leadsgen.accounting.tax.eu.dto;

import com.leadsgen.accounting.tax.eu.domain.EuTaxRate;
import java.math.BigDecimal;

/**
 * 1 dòng thuế suất EU cho trang quản lý tax. {@code rate} là phân số (0.2000 = 20%) — FE tự format
 * %. Wire key → snake_case (cấu hình Jackson toàn cục).
 */
public record EuTaxRateResponse(String code, String countryName, BigDecimal rate) {

  public static EuTaxRateResponse from(EuTaxRate e) {
    return new EuTaxRateResponse(e.getCode(), e.getCountryName(), e.getRate());
  }
}
