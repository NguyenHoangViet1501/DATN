package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

public record FactorySummaryResponse(
    String partnerName,
    Integer totalQuantity,
    BigDecimal totalRevenue
) {}
