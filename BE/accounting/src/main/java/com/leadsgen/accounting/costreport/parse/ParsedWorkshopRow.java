package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;

/**
 * 1 dòng dữ liệu xưởng trả về (file template), khớp report theo {@code packageId}.
 *
 * @param isRefund package có dòng ở sheet REFUND
 * @param paidAndRefunded package có mặt ở CẢ sheet invoice VÀ sheet refund — đã trả tiền rồi được
 *     hoàn lại, nên KHÔNG đối soát nữa (xem {@code recomputePackages}). Số tiền của {@code record}
 *     này khi đó là số của sheet INVOICE (số đã trả), không cộng thêm dòng refund.
 * @param refundTotalAmount tổng cột "Total amount" của các dòng ở sheet REFUND; {@code null} nếu
 *     package không có ở sheet refund. Tách riêng khỏi {@code totalAmount} vì với package "đã trả
 *     và refund" thì {@code totalAmount} là số PHẢI TRẢ bên sheet invoice — không có trường này thì
 *     số hoàn mất hẳn (tab "Tổng hợp invoice" không có gì để trừ).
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
    boolean paidAndRefunded,
    BigDecimal refundTotalAmount) {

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
        false,
        null);
  }
}
