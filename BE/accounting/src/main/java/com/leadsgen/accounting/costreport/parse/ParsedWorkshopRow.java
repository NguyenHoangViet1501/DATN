package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;

/** 1 dòng dữ liệu xưởng trả về (file template), khớp report theo {@code packageId}. */
public record ParsedWorkshopRow(
    String packageId,
    String partner,
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxCost,
    BigDecimal totalAmount,
    String invoiceNo,
    boolean isRefund) {

  public ParsedWorkshopRow(
      String packageId,
      String partner,
      BigDecimal baseCost,
      BigDecimal shippingFee,
      BigDecimal labelFee,
      BigDecimal taxCost,
      BigDecimal totalAmount,
      String invoiceNo) {
    this(
        packageId,
        partner,
        baseCost,
        shippingFee,
        labelFee,
        taxCost,
        totalAmount,
        invoiceNo,
        false);
  }
}
