package com.leadsgen.accounting.pricing.supplier.parse;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chuẩn hoá nhãn cột + giá trị ô của file bảng giá trả sup. Tách riêng khỏi parser để phần "đọc
 * file" chỉ còn việc duyệt cột (§1.5.1).
 */
final class SupplierLabels {

  private static final Logger log = LoggerFactory.getLogger(SupplierLabels.class);
  private static final String NA = "na";

  /** Hậu tố ngày trong nhãn cột: " 27.2.26", " (10.2.26)", " - 10/2". */
  private static final Pattern DATE_SUFFIX =
      Pattern.compile(
          "(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$");

  /** Hậu tố phiên bản: " Update", " (Update)", " - Update". */
  private static final Pattern UPDATE_SUFFIX =
      Pattern.compile("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$");

  private SupplierLabels() {}

  /** Bỏ BOM + trim. */
  static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }

  static String lower(String s) {
    return clean(s).toLowerCase(Locale.ROOT);
  }

  static String emptyToNull(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  /** Ô "Na"/rỗng → null (không áp dụng). */
  static String textOrNull(String raw) {
    String t = clean(raw);
    return (t.isEmpty() || t.equalsIgnoreCase(NA)) ? null : t;
  }

  /** Cột "Surcharge adding Item" → phần adding của cặp giá. */
  static boolean isAdding(String colName) {
    return lower(colName).contains("adding");
  }

  /** Bỏ hậu tố ngày rồi hậu tố "Update" → khối Update gộp chung key với khối gốc. */
  static String stripVersion(String label) {
    String r = DATE_SUFFIX.matcher(clean(label)).replaceAll("");
    return UPDATE_SUFFIX.matcher(r).replaceAll("").trim();
  }

  /**
   * Nhãn cột → key long-format: bỏ ngày/Update, bỏ phần trong ngoặc, còn lại UPPER_SNAKE. Vd
   * "Sleeve Print Price (3.5$)" → SLEEVE_PRINT_PRICE, "Sticker 2x2" → STICKER_2X2.
   */
  static String toKey(String label) {
    String s = stripVersion(label).replaceAll("\\(.*?\\)", " ").toUpperCase(Locale.ROOT);
    s = s.replaceAll("[^A-Z0-9]+", "_");
    return s.replaceAll("^_+|_+$", "");
  }

  /** Tiền/số trong file: "$11.33 " → 11.33; "Na"/rỗng → null; giá trị lạ → WARN + null. */
  static BigDecimal parseDecimal(String raw) {
    String t = textOrNull(raw);
    if (t == null) {
      return null;
    }
    t = t.replace("$", "").replace(",", "").trim();
    if (t.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(t);
    } catch (NumberFormatException e) {
      log.warn("Giá trị số không hợp lệ trong bảng giá trả sup, bỏ qua: '{}'", raw);
      return null;
    }
  }
}
