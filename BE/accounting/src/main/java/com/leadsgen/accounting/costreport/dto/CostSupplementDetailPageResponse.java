package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/** Trang chi tiết của 1 lần bổ sung (§1.16 list shape) — dropdown có thể rất dài nên phân trang. */
public record CostSupplementDetailPageResponse(
    List<CostSupplementDetailResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
