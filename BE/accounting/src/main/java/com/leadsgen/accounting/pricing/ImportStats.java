package com.leadsgen.accounting.pricing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Thống kê 1 lần import (mutable nội bộ) — counts + danh sách chi tiết (created/skipped). */
public class ImportStats {

  private static final int MAX_DETAIL = 500;

  private int rowsTotal;
  private int variantsPriced;
  private int variantsCreated;
  private int productsCreated;
  private int rowsSkipped;
  private final List<ImportDetail> details = new ArrayList<>();

  /**
   * Shortcode đã ghi nhận "chưa tạo" — dedupe để 1 product chỉ liệt kê 1 lần dù nhiều dòng size.
   */
  private final Set<String> pendingShortcodes = new HashSet<>();

  /**
   * variant_id đã tắt bản giá cũ trong lần import này — chỉ deactivate 1 lần/variant để không tắt
   * nhầm bản vừa ghi (variant chạm nhiều dòng: vd dòng "All color" + dòng màu cụ thể).
   */
  private final Set<String> deactivatedVariants = new HashSet<>();

  public void incRows() {
    rowsTotal++;
  }

  /**
   * @return true nếu đây là lần ĐẦU chạm variant trong import → cần tắt bản giá cũ trước khi ghi
   *     mới.
   */
  public boolean markForDeactivation(String variantId) {
    return deactivatedVariants.add(variantId);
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

  /**
   * Shortcode mới (chưa có product/variant) → CHỈ ghi nhận để tạo thủ công sau, KHÔNG tạo gì.
   * Dedupe theo shortcode (nhiều dòng size cùng shortcode chỉ liệt kê 1 lần). Không tính vào
   * productsCreated.
   */
  public void addPendingProduct(
      String shortcode, String productName, String locationId, String reason) {
    if (pendingShortcodes.add(shortcode)) {
      add(ImportDetail.notCreatedProduct(shortcode, productName, locationId, reason));
    }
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
