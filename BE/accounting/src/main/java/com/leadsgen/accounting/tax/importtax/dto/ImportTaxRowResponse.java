package com.leadsgen.accounting.tax.importtax.dto;

import java.math.BigDecimal;

/**
 * Response DTO cho tung dong thue nhap khau.
 */
public record ImportTaxRowResponse(
    Long id,
    String category,
    String productName,
    String size,
    String color,
    String shortcode,
    String locationName,
    BigDecimal taxUs,
    BigDecimal taxWw
) {}
