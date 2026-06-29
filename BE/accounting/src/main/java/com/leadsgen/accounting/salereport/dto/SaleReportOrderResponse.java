package com.leadsgen.accounting.salereport.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 1 order (gom các line-item cùng order_id) + tổng để hiển thị nhanh. JSON key → snake_case. */
public record SaleReportOrderResponse(
    String orderId,
    String sellerId,
    String sellerEmail,
    String partnerName,
    String locationId,
    String status,
    String country,
    LocalDateTime paymentDate,
    int lineCount,
    int qtyTotal,
    BigDecimal sellerPaidTotal,
    BigDecimal systemBaseCostTotal,
    BigDecimal systemShippingFeeTotal,
    BigDecimal systemTaxTotal,
    List<SaleReportLineResponse> lineItems) {}
