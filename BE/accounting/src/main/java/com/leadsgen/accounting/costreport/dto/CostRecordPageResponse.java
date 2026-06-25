package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/** Trang dữ liệu giá vốn đã lưu của 1 job (§1.16 list shape). */
public record CostRecordPageResponse(
    List<CostRecordResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
