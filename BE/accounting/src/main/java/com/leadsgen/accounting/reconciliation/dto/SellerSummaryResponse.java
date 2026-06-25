package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/** DTO đại diện báo cáo theo từng Seller. */
public record SellerSummaryResponse(
    String sellerId,
    String sellerEmail,
    BigDecimal buyerPaidSelf,
    BigDecimal sellerPaidSystem,
    BigDecimal buyerPaidActual,
    String note) {}
