package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** DTO đại diện dòng dữ liệu tổng hợp theo ngày và seller cho báo cáo, kèm ghi chú. */
public record SellerDailySummaryResponse(
    LocalDate day,
    String sellerId,
    BigDecimal buyerPaidSelf,
    BigDecimal buyerPaidActual,
    BigDecimal diff,
    String note
) {}
