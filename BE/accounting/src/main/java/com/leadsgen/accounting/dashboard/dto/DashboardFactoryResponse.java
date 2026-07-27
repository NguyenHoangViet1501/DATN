package com.leadsgen.accounting.dashboard.dto;

import java.math.BigDecimal;

/**
 * 1 dòng thống kê xưởng/partner (doc §2.4). Tên xưởng đã GỘP theo tag qua {@code
 * FactorySupResolver} (TSC + TSC TTS → TSC; tag Grand → MadEngine) — dùng chung quy tắc với báo cáo
 * nhóm xưởng để 2 nơi ra cùng con số.
 *
 * @param totalRevenue Σ buyer_paid_self của xưởng (chi phí sản xuất ban đầu theo cách tính báo cáo)
 * @param netQuantity totalQuantity − refundQuantity
 * @param netRevenue totalRevenue − amountRefund
 * @param refundRatePct refundQuantity / totalQuantity × 100 (totalQuantity = 0 → 0)
 * @param costSharePct netRevenue của xưởng / Σ netRevenue toàn kỳ × 100
 */
public record DashboardFactoryResponse(
    String partnerName,
    BigDecimal totalQuantity,
    BigDecimal totalRevenue,
    BigDecimal refundQuantity,
    BigDecimal amountRefund,
    BigDecimal netQuantity,
    BigDecimal netRevenue,
    BigDecimal refundRatePct,
    BigDecimal costSharePct) {}
