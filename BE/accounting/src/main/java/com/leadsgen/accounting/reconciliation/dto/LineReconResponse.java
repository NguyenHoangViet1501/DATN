package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/** Chi tiết đối soát 1 line-item (giá tự tính từ data, per-line). JSON key → snake_case. */
public record LineReconResponse(
    String orderId,
    String packageId,
    String shippingSeq,
    String sku,
    String ffSku,
    Integer qty,
    BigDecimal tierPrice,
    BigDecimal printFee,
    BigDecimal priorityFee,
    BigDecimal scanFee,
    BigDecimal shipSelf,
    BigDecimal baseLine,
    BigDecimal taxSelf,
    BigDecimal lineTotal,
    boolean priced,
    String note) {}
