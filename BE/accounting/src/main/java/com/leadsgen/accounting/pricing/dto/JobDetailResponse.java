package com.leadsgen.accounting.pricing.dto;

import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;

/** 1 mục chi tiết job (created product/variant hoặc skipped) — đủ trường. */
public record JobDetailResponse(
    String type,
    String shortcode,
    String productName,
    String sizeName,
    String colorName,
    String locationId,
    String sku,
    String variantId,
    Integer rowNumber,
    String reason) {

  public static JobDetailResponse from(PriceImportJobDetail d) {
    return new JobDetailResponse(
        d.getDetailType() == null ? null : d.getDetailType().name(),
        d.getShortcode(),
        d.getProductName(),
        d.getSizeName(),
        d.getColorName(),
        d.getLocationId(),
        d.getSku(),
        d.getVariantId(),
        d.getRowNumberInFile(),
        d.getReason());
  }
}
