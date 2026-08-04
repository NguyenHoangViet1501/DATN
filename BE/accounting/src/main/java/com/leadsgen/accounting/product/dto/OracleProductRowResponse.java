package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.parse.ParsedProductRow;

/** 1 dòng kết quả query Oracle để hiển thị xem trước (subset cột, JSON key → snake_case). */
public record OracleProductRowResponse(
    String locationId,
    String locationName,
    String locationTag,
    String variantId,
    String sku,
    String shortcode,
    String color,
    String size,
    String productName,
    String categoryName) {

  public static OracleProductRowResponse from(ParsedProductRow row) {
    return new OracleProductRowResponse(
        row.locationId(),
        row.locationName(),
        row.locationTag(),
        row.variantId(),
        row.sku(),
        row.shortcode(),
        row.color(),
        row.size(),
        row.productName(),
        row.categoryName());
  }
}
