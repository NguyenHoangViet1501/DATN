package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/** Trang lịch sử import giá vốn (§1.16 list shape): mỗi item là 1 job. */
public record CostImportJobPageResponse(
    List<CostImportJobResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
