package com.leadsgen.accounting.dashboard.cost.calc;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Doanh thu của 1 đơn (kỳ doanh thu đã hoàn thành).
 *
 * @param revenueSelf buyer paid tự tính theo bảng giá; null = thiếu giá
 * @param revenueActual buyer paid thực tế; null = chưa có thanh toán
 */
public record RevenueOrder(
    String orderId,
    String sellerId,
    LocalDate paymentDate,
    BigDecimal revenueSelf,
    BigDecimal revenueActual) {}
