package com.leadsgen.accounting.salereport.dto;

import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 1 line-item của order (dữ liệu lưu DB). JSON key → snake_case. */
public record SaleReportLineResponse(
    String packageId,
    String shippingSeq,
    String sku,
    String ffSku,
    String productName,
    Integer qty,
    String side,
    String addons,
    String productionMethod,
    String shippingMethod,
    String shippingGroup,
    String addState,
    String zipCode,
    BigDecimal sellerPaid,
    BigDecimal systemBaseCost,
    BigDecimal systemShippingFee,
    BigDecimal systemTax,
    BigDecimal buyerPaid,
    BigDecimal refundAmount,
    LocalDateTime paymentDate,
    LocalDateTime orderDate,
    String trackingCode,
    BigDecimal discount) {

  public static SaleReportLineResponse from(SaleReportRecord r) {
    return new SaleReportLineResponse(
        r.getPackageId(),
        r.getShippingSeq(),
        r.getSku(),
        r.getFfSku(),
        r.getProductName(),
        r.getQty(),
        r.getSide(),
        r.getAddons(),
        r.getProductionMethod(),
        r.getShippingMethod(),
        r.getShippingGroup(),
        r.getAddState(),
        r.getZipCode(),
        r.getSellerPaid(),
        r.getSystemBaseCost(),
        r.getSystemShippingFee(),
        r.getSystemTax(),
        r.getBuyerPaid(),
        r.getRefundAmount(),
        r.getPaymentDate(),
        r.getOrderDate(),
        r.getTrackingCode(),
        r.getDiscount());
  }
}
