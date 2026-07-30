package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng giá vốn parse từ file Sale report (các cột phục vụ đối soát giá vốn).
 *
 * @param country cột COUNTRY; null nếu file không có cột này (report cũ)
 * @param shippingMethod cột S_SHIPPING_METHOD; null nếu file không có cột này
 * @param shippingPaidBy giá trị thô cột "Shipping Paid By" / {@code S_SHIPPING_PAID_BY}; null nếu
 *     file không có cột này
 * @param countShippingFee có tính phí ship vào đối soát hay không (đã quy ra từ {@code
 *     shippingPaidBy} theo luật của ĐÚNG định dạng file); file không có cột paid-by → true
 */
public record ParsedCostRow(
    int rowNumber,
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    String country,
    String shippingMethod,
    String shippingSeq,
    BigDecimal supCost,
    BigDecimal supShippingFee,
    BigDecimal supLabelCost,
    BigDecimal supTaxCost,
    LocalDateTime paymentDate,
    String shippingPaidBy,
    boolean countShippingFee) {}
