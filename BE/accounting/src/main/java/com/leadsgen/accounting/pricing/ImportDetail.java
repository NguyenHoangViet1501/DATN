package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.JobDetailType;

/** 1 mục chi tiết phát sinh khi import (tạo product/variant hoặc bỏ qua), gom đủ trường. */
public record ImportDetail(
    JobDetailType type,
    String shortcode,
    String productName,
    String sizeName,
    String colorName,
    String locationId,
    String sku,
    String variantId,
    Integer rowNumber,
    String reason) {

  static ImportDetail createdProduct(String shortcode, String productName, String reason) {
    return new ImportDetail(
        JobDetailType.CREATED_PRODUCT,
        shortcode,
        productName,
        null,
        null,
        null,
        null,
        null,
        null,
        reason);
  }

  static ImportDetail createdVariant(
      String shortcode,
      String sizeName,
      String colorName,
      String locationId,
      String sku,
      String variantId,
      Integer rowNumber,
      String reason) {
    return new ImportDetail(
        JobDetailType.CREATED_VARIANT,
        shortcode,
        null,
        sizeName,
        colorName,
        locationId,
        sku,
        variantId,
        rowNumber,
        reason);
  }

  static ImportDetail skipped(
      String shortcode, String sizeName, String colorName, Integer rowNumber, String reason) {
    return new ImportDetail(
        JobDetailType.SKIPPED,
        shortcode,
        null,
        sizeName,
        colorName,
        null,
        null,
        null,
        rowNumber,
        reason);
  }
}
