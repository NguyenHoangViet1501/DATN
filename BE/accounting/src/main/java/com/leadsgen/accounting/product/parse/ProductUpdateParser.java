package com.leadsgen.accounting.product.parse;

import com.leadsgen.accounting.product.exception.ProductUpdateImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * Parse file "Update sản phẩm" (CSV header 1 dòng, đọc theo TÊN cột → không phụ thuộc thứ tự). Cột:
 * LOCATION_ID, LOCATION_NAME, LOCATION_INFO, LOCATION_TAG, PRODUCT_VARIANT_ID, PRODUCT_VARIANT_COLOR,
 * PRODUCT_VARIANT_SIZE, S_SKU, S_SHORT_CODE, PRODUCT_ID, PRODUCT_NAME, CATEGORY_ID, CATEGORY_NAME.
 * Decode tolerant (byte non-UTF8 → U+FFFD, không fail cả file). Dòng thiếu PRODUCT_VARIANT_ID/S_SKU →
 * bỏ qua.
 */
@Component
public class ProductUpdateParser {

  private static final int MAX_SKIP_REASONS = 50;

  /** Parse toàn bộ file. Trả dòng hợp lệ + số/lý do dòng bỏ qua (thiếu khóa). */
  public ParsedProductSheet parse(byte[] content) {
    // String(byte[], charset) thay byte hỏng bằng U+FFFD (không ném) → decode tolerant; bỏ BOM.
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    List<ParsedProductRow> rows = new ArrayList<>();
    List<String> skipReasons = new ArrayList<>();
    int skipped = 0;
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        int rowNumber = (int) rec.getRecordNumber() + 1; // +1: dòng 1 = header
        ParsedProductRow row = toRow(rec, rowNumber);
        if (row != null) {
          rows.add(row);
        } else {
          skipped++;
          if (skipReasons.size() < MAX_SKIP_REASONS) {
            skipReasons.add("dòng %d: thiếu PRODUCT_VARIANT_ID/S_SKU".formatted(rowNumber));
          }
        }
      }
    } catch (IOException e) {
      throw new ProductUpdateImportException("Không đọc được file cập nhật sản phẩm.", e);
    }
    if (rows.isEmpty()) {
      throw new ProductUpdateImportException(
          "File không có dòng hợp lệ (thiếu PRODUCT_VARIANT_ID/S_SKU?).");
    }
    return new ParsedProductSheet(rows, skipped, skipReasons);
  }

  private ParsedProductRow toRow(CSVRecord rec, int rowNumber) {
    String variantId = g(rec, "PRODUCT_VARIANT_ID");
    String sku = g(rec, "S_SKU");
    if (variantId.isEmpty() || sku.isEmpty()) {
      return null; // không có khóa → bỏ qua
    }
    return new ParsedProductRow(
        rowNumber,
        nullIfEmpty(g(rec, "LOCATION_ID")),
        nullIfEmpty(g(rec, "LOCATION_NAME")),
        nullIfEmpty(g(rec, "LOCATION_INFO")),
        nullIfEmpty(g(rec, "LOCATION_TAG")),
        variantId,
        nullIfEmpty(g(rec, "PRODUCT_VARIANT_COLOR")),
        nullIfEmpty(g(rec, "PRODUCT_VARIANT_SIZE")),
        sku,
        nullIfEmpty(g(rec, "S_SHORT_CODE")),
        nullIfEmpty(g(rec, "PRODUCT_ID")),
        nullIfEmpty(g(rec, "PRODUCT_NAME")),
        nullIfEmpty(g(rec, "CATEGORY_ID")),
        nullIfEmpty(g(rec, "CATEGORY_NAME")));
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  private static String nullIfEmpty(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }
}
