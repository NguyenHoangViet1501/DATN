package com.leadsgen.accounting.costreport.dto;

import java.math.BigDecimal;

/**
 * Hàng TỔNG của bảng đối soát giá vốn, tính trên TOÀN BỘ dòng khớp bộ lọc — KHÔNG phải chỉ trang
 * đang xem. Cột {@code sup*} cộng theo dòng; các cột còn lại cộng theo PACKAGE (giá trị package lặp
 * trên mọi dòng nên phải gom trước, xem {@code CostRecordRepository.findPackageTotals}). JSON key →
 * snake_case.
 */
public record CostRecordTotals(
    BigDecimal supCost,
    BigDecimal pkgBaseCms,
    BigDecimal baseCost,
    BigDecimal baseDiff,
    BigDecimal supShippingFee,
    BigDecimal pkgShipCms,
    BigDecimal shippingFee,
    BigDecimal shipDiff,
    BigDecimal supLabelCost,
    BigDecimal pkgLabelCms,
    BigDecimal labelFee,
    BigDecimal labelDiff,
    BigDecimal supTaxCost,
    BigDecimal pkgTaxCms,
    BigDecimal taxCost,
    BigDecimal taxDiff,
    BigDecimal totalCms,
    BigDecimal totalAmount,
    BigDecimal totalDiff) {}
