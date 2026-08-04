package com.leadsgen.accounting.tax.importtax.dto;

import java.math.BigDecimal;

/**
 * DTO dai dien cho mot dong thue (co the la dong tong hop hoac SKU chi tiet).
 */
public record ImportTaxProductRowResponse(
    String size,
    String color,
    String locationName,
    String locationId,
    String sku,
    BigDecimal taxUs,
    BigDecimal taxEu,
    BigDecimal taxWw,
    Long id
) {}
