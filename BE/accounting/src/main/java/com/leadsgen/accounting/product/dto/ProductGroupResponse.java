package com.leadsgen.accounting.product.dto;

import java.util.List;

/**
 * 1 product trong trang catalog: thông tin định danh + các dòng summary (theo size × location, color
 * "All color"). Chi tiết SKU lấy lazy qua endpoint /variants khi expand.
 */
public record ProductGroupResponse(
    String shortcode,
    String productName,
    String category,
    List<ProductRowResponse> rows) {}
