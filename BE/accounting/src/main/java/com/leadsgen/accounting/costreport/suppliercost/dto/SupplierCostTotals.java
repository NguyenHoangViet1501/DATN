package com.leadsgen.accounting.costreport.suppliercost.dto;

import java.math.BigDecimal;

/**
 * Hàng TỔNG của bảng đối soát giá vốn tự tính, tính trên TOÀN BỘ dòng khớp bộ lọc (không chỉ trang
 * đang xem). Cột {@code self*} cộng theo DÒNG; các cột còn lại cộng theo PACKAGE (giá trị package
 * lặp trên mọi dòng nên phải gom trước — xem {@code findPackageTotals}).
 */
public record SupplierCostTotals(
    BigDecimal selfBase,
    BigDecimal selfShip,
    BigDecimal selfLabel,
    BigDecimal selfTax,
    BigDecimal pkgSelfBase,
    BigDecimal pkgSelfShip,
    BigDecimal pkgSelfLabel,
    BigDecimal pkgSelfTax,
    BigDecimal pkgSelfTotal,
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxCost,
    BigDecimal totalAmount,
    BigDecimal baseDiff,
    BigDecimal shipDiff,
    BigDecimal labelDiff,
    BigDecimal taxDiff,
    BigDecimal totalDiff) {}
