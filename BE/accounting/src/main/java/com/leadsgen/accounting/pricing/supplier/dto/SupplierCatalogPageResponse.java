package com.leadsgen.accounting.pricing.supplier.dto;

import java.util.List;

/** Trang bảng giá trả sup (§1.16 list shape): 20 product/trang + bộ cột của tập đang xem. */
public record SupplierCatalogPageResponse(
    List<SupplierGroupResponse> items,
    SupplierCatalogColumns columns,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
