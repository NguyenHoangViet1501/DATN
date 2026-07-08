package com.leadsgen.accounting.tax.vat.dto;

import java.time.LocalDate;

/**
 * 1 dòng seller miễn VAT lấy từ Oracle (psp.TB_USER_VAT_NUMBERS). Map thẳng các cột nguồn để dùng
 * lại logic upsert. {@code id} = S_ID gốc (khóa chính).
 */
public record VatExemptSellerRow(
    String id,
    String userId,
    String vatNumber,
    String countryCode,
    String company,
    boolean valid,
    String state,
    LocalDate sourceCreated,
    LocalDate sourceUpdated) {}
