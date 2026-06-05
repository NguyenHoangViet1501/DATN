package com.leadsgen.accounting.product.dto;

/**
 * 1 dòng trong bảng catalog. Dòng summary (mức product): color = "All color", sku = null. Dòng chi
 * tiết (expand): color/sku thật.
 */
public record ProductRowResponse(
    String size,
    String color,
    String location,
    String locationId,
    String sku,
    PricedCells prices) {}
