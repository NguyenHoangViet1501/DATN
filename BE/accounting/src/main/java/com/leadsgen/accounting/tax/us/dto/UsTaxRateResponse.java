package com.leadsgen.accounting.tax.us.dto;

import com.leadsgen.accounting.tax.us.domain.UsTaxRate;
import java.math.BigDecimal;

/**
 * 1 dòng thuế suất US cho trang quản lý tax. {@code rate} là phân số (0.0875 = 8.75%) — FE tự
 * format %. Wire key → snake_case (cấu hình Jackson toàn cục).
 */
public record UsTaxRateResponse(String code, String stateName, BigDecimal rate) {

  public static UsTaxRateResponse from(UsTaxRate e) {
    return new UsTaxRateResponse(e.getCode(), e.getStateName(), e.getRate());
  }
}
