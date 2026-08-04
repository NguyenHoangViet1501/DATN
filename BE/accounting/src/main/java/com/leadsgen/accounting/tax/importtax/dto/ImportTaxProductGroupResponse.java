package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * DTO dai dien cho mot nhom thue theo product.
 */
public record ImportTaxProductGroupResponse(
    String shortcode,
    String productName,
    String category,
    List<ImportTaxProductRowResponse> rows
) {}
