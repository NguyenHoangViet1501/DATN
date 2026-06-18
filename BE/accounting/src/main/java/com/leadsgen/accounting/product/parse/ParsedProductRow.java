package com.leadsgen.accounting.product.parse;

/**
 * 1 dòng file "Update sản phẩm" đã parse từ CSV master (nguồn data server — chính xác). {@code
 * rowNumber} = số dòng trong file (cho log/skip). Giá trị rỗng → null. {@code variantId} + {@code
 * sku} là khóa bắt buộc (dòng thiếu 1 trong 2 → bỏ qua khi parse).
 */
public record ParsedProductRow(
    int rowNumber,
    String locationId,
    String locationName,
    String locationInfo,
    String locationTag,
    String variantId,
    String color,
    String size,
    String sku,
    String shortcode,
    String productId,
    String productName,
    String categoryId,
    String categoryName) {}
