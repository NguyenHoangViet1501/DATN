package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.util.List;

/** Trang kết quả đối soát order (§1.16 list shape). */
public record OrderReconPageResponse(
    List<OrderReconResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    BigDecimal buyerPaidSelfTotal,
    BigDecimal buyerPaidActualTotal,
    BigDecimal diffTotal,
    BigDecimal sellerPaidSystemTotal,
    /** Tổng Lệch T6−T0 của TOÀN bộ order khớp bộ lọc (cả report, không theo trang). */
    BigDecimal tierDiffT6T0Total) {}
