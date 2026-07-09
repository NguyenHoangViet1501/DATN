package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * Response DTO cho ket qua import thue nhap khau.
 */
public record ImportTaxSummaryResponse(
    int totalRows,
    int pricedRows,
    int createdRows,
    int skippedRows,
    List<String> details
) {}
