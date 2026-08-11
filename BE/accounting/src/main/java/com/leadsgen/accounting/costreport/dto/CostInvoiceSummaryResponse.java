package com.leadsgen.accounting.costreport.dto;

import java.math.BigDecimal;

/**
 * Một thẻ "Invoice summary" của tab tổng hợp: toàn bộ số tiền THEO XƯỞNG (hoá đơn) của một {@code
 * invoice_no} trong kỳ. JSON key → snake_case.
 *
 * <p>Bốn dòng phí + {@code orderCharges} chỉ gồm các package KHÔNG phải đơn refund; tiền hoàn gom
 * riêng vào {@code refunds} theo đúng yêu cầu kế toán: chỉ lấy TỔNG tiền hoàn của đơn, không tách
 * ra base/ship/label/tax.
 *
 * <p>{@code refunds} gồm CẢ HAI loại: đơn chỉ có ở sheet refund, và đơn "đã trả và refund" (có ở cả
 * hai sheet) — loại sau vẫn nằm trong 4 dòng phí vì số phải trả là số bên sheet invoice.
 *
 * @param invoiceNo rỗng = nhóm package CHƯA có số hoá đơn (vẫn hiện thành 1 thẻ để không thất thoát
 *     tiền khỏi tab)
 * @param packageCount số package tính phí (không gồm đơn refund)
 * @param refundPackageCount số đơn có tiền hoàn gộp vào dòng {@code refunds}
 * @param itemCount tổng quantity của các package tính phí — số hiện ở "Item charges (n items)"
 * @param orderCharges {@code itemCharges + shippingFee + labelFee + taxFee}
 * @param refunds tổng tiền hoàn, luôn ÂM hoặc 0 để FE hiện thẳng như ảnh mẫu (-$38.04)
 * @param amountDue {@code orderCharges + refunds} — số phải trả cho hoá đơn này
 */
public record CostInvoiceSummaryResponse(
    String invoiceNo,
    int packageCount,
    int refundPackageCount,
    long itemCount,
    BigDecimal itemCharges,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxFee,
    BigDecimal orderCharges,
    BigDecimal refunds,
    BigDecimal amountDue) {}
