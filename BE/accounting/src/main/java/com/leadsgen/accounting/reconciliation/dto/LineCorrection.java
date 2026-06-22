package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/**
 * 1 dòng sửa tay từ file kế toán xuất ra (đơn chưa khớp) rồi sửa lại số tự tính. Khóa định danh dòng
 * = (orderId, packageId, shippingSeq, sku). Các số {@code null} = cột để trống / không sửa.
 */
public record LineCorrection(
    String orderId,
    String packageId,
    String shippingSeq,
    String sku,
    BigDecimal baseSelf,
    BigDecimal shipSelf,
    BigDecimal taxSelf,
    BigDecimal scanSelf,
    String note) {}
