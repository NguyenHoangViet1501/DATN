package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;

/**
 * 1 dòng dữ liệu xưởng trả về (file template), khớp report theo {@code packageId}.
 *
 * @param isRefund package có dòng ở sheet REFUND
 * @param paidAndRefunded package có mặt ở CẢ sheet invoice VÀ sheet refund — đã trả tiền rồi được
 *     hoàn lại, nên KHÔNG đối soát nữa (xem {@code recomputePackages}). Số tiền của {@code record}
 *     này khi đó là số của sheet INVOICE (số đã trả), không cộng thêm dòng refund.
 */
public record ParsedWorkshopRow(
    String packageId,
    String partner,
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxCost,
    BigDecimal totalAmount,
    String invoiceNo,
    boolean isRefund,
    boolean paidAndRefunded) {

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
        false,
        false);
  }
}
