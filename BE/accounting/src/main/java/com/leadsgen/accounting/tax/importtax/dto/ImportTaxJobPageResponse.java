package com.leadsgen.accounting.tax.importtax.dto;

import java.util.List;

/**
 * Trang lich su import thue (§1.16 list shape): moi item la 1 job (KHONG kem details — list nhe;
 * chi tiet lay lazy qua GET /imports/{id} khi expand).
 */
public record ImportTaxJobPageResponse(
    List<ImportTaxJobResponse> items, int page, int size, long totalElements, int totalPages) {}
