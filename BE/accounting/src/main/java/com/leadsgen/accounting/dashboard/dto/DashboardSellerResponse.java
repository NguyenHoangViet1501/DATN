package com.leadsgen.accounting.dashboard.dto;

import java.math.BigDecimal;

/**
 * 1 dòng bảng xếp hạng Seller theo doanh thu tự tính (doc §2.3). {@code sellerEmail} tra từ
 * seller_tier_history (report chỉ mang seller_id); không tra được → null.
 *
 * @param revenueSharePct tỷ trọng buyerPaidSelf của seller / Σ buyerPaidSelf toàn kỳ × 100
 */
public record DashboardSellerResponse(
    String sellerId,
    String sellerEmail,
    BigDecimal buyerPaidSelf,
    BigDecimal buyerPaidActual,
    BigDecimal buyerPaidCms,
    BigDecimal tierDiffT6T0,
    long totalOrders,
    long matchedCount,
    long mismatchCount,
    BigDecimal revenueSharePct) {}
