package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.domain.ProductUpdateJobDetail;
import java.time.Instant;

/** 1 dòng lịch sử chi tiết update sản phẩm (FE drill-down). JSON key → snake_case. */
public record ProductUpdateJobDetailResponse(
    String action,
    Integer rowNumber,
    String shortcode,
    String sku,
    String variantId,
    String locationId,
    String field,
    String oldValue,
    String newValue,
    String note,
    Instant createdAt) {

  public static ProductUpdateJobDetailResponse from(ProductUpdateJobDetail d) {
    return new ProductUpdateJobDetailResponse(
        d.getAction() == null ? null : d.getAction().name(),
        d.getRowNumberInFile(),
        d.getShortcode(),
        d.getSku(),
        d.getVariantId(),
        d.getLocationId(),
        d.getField(),
        d.getOldValue(),
        d.getNewValue(),
        d.getNote(),
        d.getCreatedAt());
  }
}
