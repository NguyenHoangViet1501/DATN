package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import java.math.BigDecimal;

/** 1 dòng giá vốn đã lưu (6 cột). JSON key → snake_case. */
public record CostRecordResponse(
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    BigDecimal supCost,
    BigDecimal supShippingFee) {

  public static CostRecordResponse from(CostRecord r) {
    return new CostRecordResponse(
        r.getOrderId(),
        r.getPackageId(),
        r.getBurgerSku(),
        r.getSupSku(),
        r.getSupCost(),
        r.getSupShippingFee());
  }
}
