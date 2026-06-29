package com.leadsgen.accounting.product.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Các ô giá của 1 dòng (tier + side fee + addon + shipping). Dạng Map để FE dựng cột động (union
 * key trong trang). Rỗng = chưa import giá → FE hiển thị trống.
 *
 * @param tiers key = TierCode (STARTER..DIAMOND) → giá bán
 * @param sideFees key = fee_type (FRONT_BACK, SLEEVE...) → phí mặt thêm
 * @param addons key = AddonType (PRIORITY, ORDER_WITH_LABEL, PROACTIVE_TRACKING)
 * @param shipping key = "&lt;METHOD&gt;_&lt;ZONE&gt;" (vd STANDARD_US_STATE)
 */
public record PricedCells(
    Map<String, BigDecimal> tiers,
    Map<String, BigDecimal> sideFees,
    Map<String, AmountPair> addons,
    Map<String, AmountPair> shipping) {}
