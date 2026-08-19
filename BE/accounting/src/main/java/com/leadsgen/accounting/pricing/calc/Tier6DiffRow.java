package com.leadsgen.accounting.pricing.calc;

import java.math.BigDecimal;

/**
 * 1 dòng kết quả đối chiếu giá tier 6. Chỉ các dòng ĐÁNG XEM (CHANGED / ADDED / SKU_NOT_FOUND) được
 * trả ra ngoài; dòng UNCHANGED chỉ được đếm (chiếm phần lớn trong hơn 20k dòng Oracle).
 *
 * @param action phân loại dòng.
 * @param variantId variant sẽ ghi giá; null khi SKU_NOT_FOUND.
 * @param oldPrice giá tier 6 đang lưu; null khi chưa có (ADDED) hoặc SKU_NOT_FOUND.
 * @param newPrice giá tier 6 từ Oracle.
 */
public record Tier6DiffRow(
    Tier6DiffAction action,
    String sku,
    String variantId,
    String shortcode,
    String productName,
    String sizeName,
    String colorName,
    String locationTag,
    BigDecimal oldPrice,
    BigDecimal newPrice) {}
