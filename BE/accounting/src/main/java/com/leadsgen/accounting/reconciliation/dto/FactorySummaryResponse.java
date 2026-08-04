package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/**
 * Doanh thu 1 nhóm xưởng (sup). {@code totalQuantity}/{@code totalRevenue} từ đối soát; {@code
 * refundQuantity}/{@code amountRefund} từ file refund (0 nếu chưa import). FE tính: Total quantity
 * = totalQuantity − refundQuantity; Net revenue = totalRevenue − amountRefund.
 */
public record FactorySummaryResponse(
    String partnerName,
    Integer totalQuantity,
    BigDecimal totalRevenue,
    BigDecimal refundQuantity,
    BigDecimal amountRefund) {}
