package com.leadsgen.accounting.pricing;

import java.util.ArrayList;
import java.util.List;

/** Thống kê 1 lần import (mutable nội bộ) — counts + danh sách chi tiết (created/skipped). */
public class ImportStats {

  private static final int MAX_DETAIL = 500;

  private int rowsTotal;
  private int variantsPriced;
  private int variantsCreated;
  private int productsCreated;
  private int rowsSkipped;
  private final List<ImportDetail> details = new ArrayList<>();

  public void incRows() {
    rowsTotal++;
  }

  public void addPriced(int n) {
    variantsPriced += n;
  }

  public void addCreatedProduct(String shortcode, String productName, String reason) {
    productsCreated++;
    add(ImportDetail.createdProduct(shortcode, productName, reason));
  }

  public void addCreatedVariant(
      String shortcode,
      String sizeName,
      String colorName,
      String locationId,
      String sku,
      String variantId,
      int rowNumber,
      String reason) {
    variantsCreated++;
    add(
        ImportDetail.createdVariant(
            shortcode, sizeName, colorName, locationId, sku, variantId, rowNumber, reason));
  }

  public void skip(
      String shortcode, String sizeName, String colorName, int rowNumber, String reason) {
    rowsSkipped++;
    add(ImportDetail.skipped(shortcode, sizeName, colorName, rowNumber, reason));
  }

  private void add(ImportDetail detail) {
    if (details.size() < MAX_DETAIL) {
      details.add(detail);
    }
  }

  public int rowsTotal() {
    return rowsTotal;
  }

  public int variantsPriced() {
    return variantsPriced;
  }

  public int variantsCreated() {
    return variantsCreated;
  }

  public int productsCreated() {
    return productsCreated;
  }

  public int rowsSkipped() {
    return rowsSkipped;
  }

  public List<ImportDetail> details() {
    return List.copyOf(details);
  }
}
