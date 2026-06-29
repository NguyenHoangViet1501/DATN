package com.leadsgen.accounting.product.dto;

import java.util.List;

/** Trang catalog product (§1.16 list shape): 20 product/trang + bộ cột cố định toàn cục. */
public record ProductCatalogPageResponse(
    List<ProductGroupResponse> items,
    CatalogColumns columns,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
