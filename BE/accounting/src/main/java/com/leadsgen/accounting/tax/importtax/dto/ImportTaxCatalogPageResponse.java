package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * DTO phan trang cho catalog thue nhap khau.
 */
public record ImportTaxCatalogPageResponse(
    List<ImportTaxProductGroupResponse> items,
    long totalElements,
    int totalPages
) {}
