package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 1 dòng giá vốn parse từ file Sale report (các cột phục vụ đối soát giá vốn). */
public record ParsedCostRow(
    int rowNumber,
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    String shippingSeq,
    BigDecimal supCost,
    BigDecimal supShippingFee,
    BigDecimal supLabelCost,
    BigDecimal supTaxCost,
    LocalDateTime paymentDate) {}
