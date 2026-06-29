package com.leadsgen.accounting.salereport.dto;

import java.util.List;

/** Trang lịch sử import Sale report (§1.16 list shape): mỗi item là 1 job. */
public record SaleReportImportJobPageResponse(
    List<SaleReportImportJobResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
