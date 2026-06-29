package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.domain.ProductUpdateAction;

/**
 * 1 mục chi tiết thay đổi phát sinh khi update sản phẩm (carrier nội bộ importer → job). Gom đủ
 * trường để dựng lịch sử "đã update cái gì và như nào" (cũ→mới).
 */
public record ProductUpdateDetail(
    ProductUpdateAction action,
    Integer rowNumber,
    String shortcode,
    String sku,
    String variantId,
    String locationId,
    String field,
    String oldValue,
    String newValue,
    String note) {

  public static ProductUpdateDetail variantCreated(
      Integer rowNumber, String shortcode, String sku, String variantId, String locationId) {
    return new ProductUpdateDetail(
        ProductUpdateAction.VARIANT_CREATED,
        rowNumber,
        shortcode,
        sku,
        variantId,
        locationId,
        null,
        null,
        null,
        "tạo variant mới");
  }

  public static ProductUpdateDetail variantDeleted(
      String shortcode, String sku, String variantId, String locationId, String note) {
    return new ProductUpdateDetail(
        ProductUpdateAction.VARIANT_DELETED,
        null,
        shortcode,
        sku,
        variantId,
        locationId,
        null,
        null,
        null,
        note);
  }

  public static ProductUpdateDetail skuUpdated(
      Integer rowNumber,
      String shortcode,
      String variantId,
      String locationId,
      String oldSku,
      String newSku) {
    return new ProductUpdateDetail(
        ProductUpdateAction.SKU_UPDATED,
        rowNumber,
        shortcode,
        newSku,
        variantId,
        locationId,
        "sku",
        oldSku,
        newSku,
        null);
  }

  public static ProductUpdateDetail locationCreated(String locationId, String name) {
    return new ProductUpdateDetail(
        ProductUpdateAction.LOCATION_CREATED,
        null,
        null,
        null,
        null,
        locationId,
        null,
        null,
        name,
        "tạo location mới");
  }

  public static ProductUpdateDetail locationUpdated(
      String locationId, String field, String oldValue, String newValue) {
    return new ProductUpdateDetail(
        ProductUpdateAction.LOCATION_UPDATED,
        null,
        null,
        null,
        null,
        locationId,
        field,
        oldValue,
        newValue,
        null);
  }

  public static ProductUpdateDetail productCreated(String shortcode, String name) {
    return new ProductUpdateDetail(
        ProductUpdateAction.PRODUCT_CREATED,
        null,
        shortcode,
        null,
        null,
        null,
        null,
        null,
        name,
        "tạo product mới");
  }

  public static ProductUpdateDetail categoryCreated(String name) {
    return new ProductUpdateDetail(
        ProductUpdateAction.CATEGORY_CREATED,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        name,
        "tạo category mới");
  }

  public static ProductUpdateDetail skipped(
      Integer rowNumber, String shortcode, String variantId, String reason) {
    return new ProductUpdateDetail(
        ProductUpdateAction.SKIPPED,
        rowNumber,
        shortcode,
        null,
        variantId,
        null,
        null,
        null,
        null,
        reason);
  }
}
