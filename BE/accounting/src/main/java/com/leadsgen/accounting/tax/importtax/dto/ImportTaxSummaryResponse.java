package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * Response DTO cho ket qua import thue nhap khau. {@code jobId} = job vua tao (xem o tab Lich su
 * import); NULL neu file khong co dong hop le.
 */
public record ImportTaxSummaryResponse(
    String jobId,
    int totalRows,
    int pricedRows,
    int createdRows,
    int skippedRows,
    List<String> details
) {}
