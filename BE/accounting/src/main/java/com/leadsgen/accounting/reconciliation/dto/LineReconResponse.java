package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/** Chi tiết đối soát 1 line-item (giá tự tính từ data). JSON key → snake_case. */
public record LineReconResponse(
    String sku,
    String ffSku,
    Integer qty,
    BigDecimal tierPrice,
    BigDecimal printFee,
    BigDecimal priorityFee,
    BigDecimal scanFee,
    BigDecimal baseLine,
    boolean priced,
    String note) {}
