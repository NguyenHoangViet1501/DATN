package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/** Kết quả import giá vốn (nội bộ, importer → job). */
public record CostImportSummary(
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    List<String> skipReasons) {}
