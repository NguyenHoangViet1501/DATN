package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.util.Map;

/** DTO đại diện báo cáo theo từng Seller. */
public record SellerSummaryResponse(
    String sellerId,
    String sellerEmail,
    BigDecimal buyerPaidSelf,
    BigDecimal sellerPaidSystem,
    BigDecimal buyerPaidActual,
    /**
     * Σ Lệch T6−T0 (giá T0 − giá T6 × qty) các dòng của seller — seller tier6 đang rẻ hơn T0 bao
     * nhiêu.
     */
    BigDecimal tierDiffT6T0,
    String note,
    /** Tổng "tự tính" theo NGÀY (key = ngày ISO yyyy-MM-dd) → giá của seller trong ngày đó. */
    Map<String, BigDecimal> dailySelf) {}
