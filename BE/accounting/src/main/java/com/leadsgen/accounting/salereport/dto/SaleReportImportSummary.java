package com.leadsgen.accounting.salereport.dto;

import java.util.List;

/** Kết quả import Sale report (nội bộ, importer → job). */
public record SaleReportImportSummary(
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    List<String> skipReasons) {}
