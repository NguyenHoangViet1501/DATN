package com.leadsgen.accounting.product.dto;

import java.util.List;

/** Trang lịch sử job "Update sản phẩm" (§1.16 list shape): mỗi item là 1 job. */
public record ProductUpdateJobPageResponse(
    List<ProductUpdateJobResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
