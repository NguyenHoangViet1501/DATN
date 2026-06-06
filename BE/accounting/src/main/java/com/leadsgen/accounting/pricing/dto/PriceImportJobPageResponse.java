package com.leadsgen.accounting.pricing.dto;

import java.util.List;

/**
 * Trang lịch sử import (§1.16 list shape): mỗi item là 1 job (KHÔNG kèm details — list nhẹ, tránh
 * N+1; chi tiết lấy lazy qua GET /price-imports/{id} khi expand).
 */
public record PriceImportJobPageResponse(
    List<PriceImportJobResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
