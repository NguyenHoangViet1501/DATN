package com.leadsgen.accounting.pricing.calc;

import java.math.BigDecimal;

/**
 * Ảnh chụp giá tier 6 hiện tại của 1 variant trong hệ thống — input đã nạp sẵn cho {@link
 * Tier6DiffCalculator} (calc không được đụng repository, §1.5.1).
 *
 * @param variantId id variant (product_variants.id).
 * @param sku SKU của variant — khoá khớp với dòng Oracle.
 * @param locationId location của variant (1 SKU có thể tồn tại ở nhiều xưởng).
 * @param currentPrice giá TIER_6/FACTORY đang lưu; null = chưa có giá tier 6.
 */
public record VariantTier6Snapshot(
    String variantId, String sku, String locationId, BigDecimal currentPrice) {}
