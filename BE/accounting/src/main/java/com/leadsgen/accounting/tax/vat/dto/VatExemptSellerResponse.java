package com.leadsgen.accounting.tax.vat.dto;

import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import java.time.LocalDate;

/**
 * 1 dòng seller miễn VAT cho trang quản lý tax. Wire key → snake_case (cấu hình Jackson toàn cục);
 * ngày dạng ISO (yyyy-MM-dd).
 */
public record VatExemptSellerResponse(
    String id,
    String userId,
    String vatNumber,
    String countryCode,
    String company,
    boolean valid,
    String state,
    LocalDate sourceCreated,
    LocalDate sourceUpdated) {

  public static VatExemptSellerResponse from(VatExemptSeller s) {
    return new VatExemptSellerResponse(
        s.getId(),
        s.getUserId(),
        s.getVatNumber(),
        s.getCountryCode(),
        s.getCompany(),
        s.isValid(),
        s.getState(),
        s.getSourceCreated(),
        s.getSourceUpdated());
  }
}
