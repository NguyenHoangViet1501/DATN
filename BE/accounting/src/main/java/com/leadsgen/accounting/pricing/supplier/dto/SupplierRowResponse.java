package com.leadsgen.accounting.pricing.supplier.dto;

import java.time.LocalDate;

/**
 * 1 dòng bảng giá trả sup. Dòng summary (mức product): color = "All color", sku = null. Dòng chi
 * tiết (expand): color/sku thật. {@code applyFrom}/{@code applyTo} = đợt giá đang hiển thị.
 */
public record SupplierRowResponse(
    String size,
    String color,
    String location,
    String locationId,
    String sku,
    SupplierPriceCells prices,
    LocalDate applyFrom,
    LocalDate applyTo) {}
