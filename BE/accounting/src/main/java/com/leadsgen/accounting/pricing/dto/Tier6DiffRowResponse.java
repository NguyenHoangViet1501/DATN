package com.leadsgen.accounting.pricing.dto;

import com.leadsgen.accounting.pricing.calc.Tier6DiffRow;
import java.math.BigDecimal;

/** 1 dòng chênh lệch giá tier 6 hiển thị ở màn xem trước. JSON key → snake_case. */
public record Tier6DiffRowResponse(
    String action,
    String sku,
    String variantId,
    String shortcode,
    String productName,
    String sizeName,
    String colorName,
    String locationTag,
    BigDecimal oldPrice,
    BigDecimal newPrice) {

  public static Tier6DiffRowResponse from(Tier6DiffRow row) {
    return new Tier6DiffRowResponse(
        row.action().name(),
        row.sku(),
        row.variantId(),
        row.shortcode(),
        row.productName(),
        row.sizeName(),
        row.colorName(),
        row.locationTag(),
        row.oldPrice(),
        row.newPrice());
  }
}
