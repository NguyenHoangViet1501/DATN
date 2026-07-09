package com.leadsgen.accounting.tax.importtax.dto;

import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJobDetail;

/** 1 muc chi tiet job import thue (base chua co tren DB hoac dong bi bo) — du truong. */
public record ImportTaxJobDetailResponse(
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

  public static ImportTaxJobDetailResponse from(ImportTaxJobDetail d) {
    return new ImportTaxJobDetailResponse(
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
