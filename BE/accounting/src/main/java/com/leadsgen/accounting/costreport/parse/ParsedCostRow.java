package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;

/** 1 dòng giá vốn parse từ file Sale report (chỉ 6 cột phục vụ đối soát giá vốn). */
public record ParsedCostRow(
    int rowNumber,
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    BigDecimal supCost,
    BigDecimal supShippingFee) {}
