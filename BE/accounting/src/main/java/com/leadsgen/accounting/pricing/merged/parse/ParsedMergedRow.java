package com.leadsgen.accounting.pricing.merged.parse;

import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 1 dòng "giá đầy đủ" (file MERGED) đã parse. Khác file cũ: định danh trực tiếp bằng {@code sku}
 * (SKU chi tiết), không qua shortcode+size+color. {@code locationLabel} = cột location cuối file
 * (vd "rocky") — dùng khi SKU chưa có trong DB để tạo mới. Giá trị "Na"/rỗng → null.
 */
public record ParsedMergedRow(
    int rowNumber,
    String sku,
    String productName,
    String category,
    String color,
    String size,
    String locationLabel,
    String shippingGroup,
    BigDecimal point,
    Map<TierCode, BigDecimal> tierPrices,
    Map<String, BigDecimal> sideFees,
    List<AddonValue> addons,
    List<ShippingValue> shippingPrices) {}
