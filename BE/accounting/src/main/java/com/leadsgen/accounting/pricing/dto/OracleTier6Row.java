package com.leadsgen.accounting.pricing.dto;

import java.math.BigDecimal;

/**
 * 1 dòng bảng giá tier 6 query trực tiếp từ Oracle (thay file CSV export tay). {@code price} có thể
 * null khi Oracle không tính ra giá tier 6 cho SKU đó — dòng như vậy bị bỏ qua khi đối chiếu.
 *
 * @param sku S_SKU của variant (khoá khớp sang product_variants).
 * @param shortcode shortcode sản phẩm (hiển thị).
 * @param productName tên hiển thị sản phẩm (hiển thị).
 * @param categoryName danh mục (hiển thị).
 * @param sizeName size (hiển thị).
 * @param colorName màu (hiển thị).
 * @param locationTag tag xưởng (S_TAG của partner) — cũng là bộ lọc khi query.
 * @param price giá tier 6 Oracle tính ra (dropship price trừ chiết khấu bậc 6).
 */
public record OracleTier6Row(
    String sku,
    String shortcode,
    String productName,
    String categoryName,
    String sizeName,
    String colorName,
    String locationTag,
    BigDecimal price) {}
