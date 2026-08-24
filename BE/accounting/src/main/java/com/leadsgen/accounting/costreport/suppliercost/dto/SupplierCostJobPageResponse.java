package com.leadsgen.accounting.costreport.suppliercost.dto;

import java.util.List;

/** Trang lịch sử đối soát giá vốn tự tính (§1.16 list shape). */
public record SupplierCostJobPageResponse(
    List<SupplierCostJobResponse> items, int page, int size, long totalElements, int totalPages) {}
