package com.leadsgen.accounting.salereport.parse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng Sale report đã parse + ép kiểu (chưa gắn audit/snapshot). {@code rowNumber} = số dòng
 * trong file (cho log/skip). side/addons là chuỗi JSON dựng sẵn. Giá trị rỗng/"Na" → null.
 */
public record ParsedSaleRow(
    int rowNumber,
    // khóa line-item
    String orderId,
    String packageId,
    String shippingSeq,
    String sku,
    // định danh
    String ffSku,
    String productName,
    String orderRef,
    String orderType,
    String status,
    // dimension
    String sellerId,
    String sellerEmail,
    String partnerName,
    String shippingMethod,
    String shippingGroup,
    String country,
    String addState,
    String zipCode,
    Integer qty,
    String plfVersion,
    // JSON
    String side,
    String addons,
    String productionMethod,
    // giá trị hệ thống
    BigDecimal sellerPaid,
    BigDecimal systemBaseCost,
    BigDecimal systemShippingFee,
    BigDecimal systemTax,
    BigDecimal buyerPaid,
    BigDecimal discount,
    // ngày
    LocalDateTime paymentDate,
    LocalDateTime orderDate,
    LocalDateTime acceptedDate,
    LocalDateTime shippedDate,
    BigDecimal refundAmount,
    LocalDateTime refundDate,
    // trace thanh toán
    String paymentMethod,
    String transactionId,
    String trackingCode,
    String ioss,
    // Chuỗi JSON THÔ của cột S_PARTNER_TAX_SNAPSHOT — thuế mà partner chốt cho đơn (vd sale tax US
    // theo bang). Giữ nguyên chuỗi ở tầng parse; tầng tính giá vốn tự đọc ra thứ nó cần.
    String partnerTaxSnapshot) {}
