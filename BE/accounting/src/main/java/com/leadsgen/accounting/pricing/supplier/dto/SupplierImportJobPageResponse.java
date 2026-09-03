package com.leadsgen.accounting.pricing.supplier.dto;

import java.util.List;

/**
 * Trang lịch sử import giá trả sup (§1.16 list shape): mỗi item là 1 job, KHÔNG kèm details (list
 * nhẹ; chi tiết lấy qua GET /supplier-prices/imports/{id} khi expand).
 */
public record SupplierImportJobPageResponse(
    List<SupplierImportJobResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
