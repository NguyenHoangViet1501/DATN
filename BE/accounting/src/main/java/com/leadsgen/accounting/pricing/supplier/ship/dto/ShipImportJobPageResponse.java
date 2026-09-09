package com.leadsgen.accounting.pricing.supplier.ship.dto;

import java.util.List;

/** Trang lịch sử import giá ship trả sup (§1.16 list shape). */
public record ShipImportJobPageResponse(
    List<ShipImportJobResponse> items, int page, int size, long totalElements, int totalPages) {}
