package com.leadsgen.accounting.dashboard.dto;

import java.math.BigDecimal;

/**
 * Thẻ chỉ số KPI tổng quan của Dashboard đối soát doanh thu (doc dashboard_analytics_mapping §2.1).
 * Mọi số tiền đã làm tròn 2 số thập phân (HALF_UP, §1.8); mọi % làm tròn 2 số thập phân.
 *
 * @param buyerPaidActualTotal Σ buyer_paid_actual (tiền buyer thực trả, từ payment history)
 * @param buyerPaidSelfTotal Σ buyer_paid_self (hệ thống tự tính theo tier)
 * @param revenueGrowthPct % tăng trưởng buyerPaidActualTotal so với KỲ TRƯỚC cùng độ dài; kỳ trước
 *     bằng 0 → 0
 * @param buyerPaidClTotal chênh lệch CL = thực tế − tự tính
 * @param buyerPaidCmsTotal Σ (seller_paid_system + scan_self)
 * @param diffSelfCmsTotal tự tính − CMS
 * @param tierDiffT6T0Total Σ tier_diff_t6_t0 (cashback tier6)
 * @param factoryRevenueNetTotal doanh thu xưởng sau refund = Σ totalRevenue − Σ amountRefund
 * @param factoryRefundTotal Σ amount_refund của các xưởng trong kỳ
 * @param totalOrders tổng số đơn (đã khử trùng giữa các lần import)
 * @param matchRatePct matchedOrders / totalOrders × 100
 * @param totalDiscrepancyAmount Σ |diff| của các đơn MISMATCH
 */
public record DashboardKpiResponse(
    BigDecimal buyerPaidActualTotal,
    BigDecimal buyerPaidSelfTotal,
    BigDecimal revenueGrowthPct,
    BigDecimal buyerPaidClTotal,
    BigDecimal buyerPaidCmsTotal,
    BigDecimal diffSelfCmsTotal,
    BigDecimal tierDiffT6T0Total,
    BigDecimal factoryRevenueNetTotal,
    BigDecimal factoryRefundTotal,
    long totalOrders,
    long matchedOrders,
    long mismatchedOrders,
    long missingPriceOrders,
    long noPaymentOrders,
    BigDecimal matchRatePct,
    BigDecimal totalDiscrepancyAmount) {}
