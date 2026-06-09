package com.leadsgen.accounting.reconciliation.dto;

import java.util.List;

/** Trang kết quả đối soát order (§1.16 list shape). */
public record OrderReconPageResponse(
    List<OrderReconResponse> items, int page, int size, long totalElements, int totalPages) {}
