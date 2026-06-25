package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import java.math.BigDecimal;

/**
 * 1 dòng đối soát giá vốn đã lưu. supCost/supShippingFee là số CMS (từ report); base_cost/shipping_fee
 * là số xưởng (file template), kèm chênh lệch. JSON key → snake_case.
 */
public record CostRecordResponse(
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    String partner,
    BigDecimal supCost,
    BigDecimal supShippingFee,
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal totalAmount,
    BigDecimal baseDiff,
    BigDecimal shipDiff,
    String invoiceNo) {

  public static CostRecordResponse from(CostRecord r) {
    return new CostRecordResponse(
        r.getOrderId(),
        r.getPackageId(),
        r.getBurgerSku(),
        r.getSupSku(),
        r.getPartner(),
        r.getSupCost(),
        r.getSupShippingFee(),
        r.getBaseCost(),
        r.getShippingFee(),
        r.getTotalAmount(),
        r.getBaseDiff(),
        r.getShipDiff(),
        r.getInvoiceNo());
  }
}
