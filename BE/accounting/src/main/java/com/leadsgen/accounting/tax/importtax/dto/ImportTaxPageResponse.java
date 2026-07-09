package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * Response DTO cho trang danh sach thue nhap khau.
 */
public record ImportTaxPageResponse(
    List<ImportTaxRowResponse> items,
    long totalElements,
    int totalPages
) {}
