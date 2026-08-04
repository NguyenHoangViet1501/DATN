package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/**
 * 1 dòng sửa tay từ file kế toán xuất ra (đơn chưa khớp) rồi sửa lại số tự tính. Khóa định danh
 * dòng = (orderId, packageId, shippingSeq, sku). Các số {@code null} = cột để trống / không sửa.
 * {@code tier} != null = SỬA TIER cho đơn (tính lại theo bảng giá tier đó); 1 dòng CHỈ được sửa tier
 * HOẶC base/ship/tax, không cả hai.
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
    Integer tier,
    String note) {}
