package com.leadsgen.accounting.salereport.dto;

import java.util.List;

/** Trang order của 1 lần import (§1.16 list shape). */
public record SaleReportOrderPageResponse(
    List<SaleReportOrderResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
