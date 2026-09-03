package com.leadsgen.accounting.pricing.supplier.dto;

import java.util.List;

/**
 * 1 product trong bảng giá trả sup: định danh + các dòng summary (size × location, color "All
 * color"). Chi tiết SKU lấy lazy qua endpoint /variants khi expand.
 */
public record SupplierGroupResponse(
    String shortcode, String productName, String category, List<SupplierRowResponse> rows) {}
