package com.leadsgen.accounting.costreport.parse;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parse file Sale report cho đối soát giá vốn — đọc theo TÊN cột (không phụ thuộc thứ tự), CHỈ giữ
 * 6 cột: S_ORDER_ID, PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE. Decode tolerant
 * (file có byte non-UTF8 ở cột khác không ảnh hưởng). Số rỗng/"Na" → null. Dòng thiếu order_id/sku
 * → bỏ qua.
 */
@Component
public class CostReportParser {

  private static final Logger log = LoggerFactory.getLogger(CostReportParser.class);
  private static final String NA = "na";
  private static final int MAX_SKIP_REASONS = 50;

  // PAYMENT_DATE trong file report có nhiều định dạng (giống Sale report): có giờ → LocalDateTime;
  // chỉ ngày → atStartOfDay. Thử lần lượt các pattern khoan dung (d/M/H 1-2 chữ số).
  private static final List<DateTimeFormatter> DATE_TIME_FORMATS =
      List.of(
          fmt("d/M/yyyy H:mm:ss"),
          fmt("d/M/yyyy H:mm"),
          fmt("dd-MM-yyyy HH:mm:ss"),
          fmt("d-M-yyyy H:mm:ss"),
          fmt("d-M-yyyy H:mm"),
          fmt("d/M/yy H:mm:ss"),
          fmt("d/M/yy H:mm"));
  private static final List<DateTimeFormatter> DATE_ONLY_FORMATS =
      List.of(
          fmt("d-MMM-yyyy"),
          fmt("d-MMM-yy"),
          fmt("d/M/yyyy"),
          fmt("d-M-yyyy"),
          fmt("dd-MM-yyyy"),
          // Năm 2 chữ số (04/07/26) → suy ra 20xx. Đặt SAU các pattern yyyy để không cướp mất
          // "04/07/2026".
          fmt("d/M/yy"),
          fmt("d-M-yy"));

  private static DateTimeFormatter fmt(String pattern) {
    return new DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern(pattern)
        .toFormatter(Locale.ENGLISH);
  }

  /** Parse toàn bộ file. Trả dòng hợp lệ + số/lý do dòng bỏ qua (thiếu khóa). */
  public ParsedCostSheet parse(byte[] content) {
    // Hỗ trợ cả CSV lẫn XLSX: XLSX → convert sheet đầu sang CSV; CSV → decode tolerant. Bỏ BOM.
    String text = toCsvText(content);
    List<ParsedCostRow> rows = new ArrayList<>();
    List<String> skipReasons = new ArrayList<>();
    int skipped = 0;
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            // Cho phép cột không tên để Commons CSV KHÔNG ném "A header name is missing" → tự kiểm
            // tra cột bắt buộc bên dưới rồi báo lỗi thân thiện.
            .setAllowMissingColumnNames(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      Map<String, String> headers = headerLookup(parser);
      validateHeaders(headers);
      for (CSVRecord rec : parser) {
        int rowNumber = (int) rec.getRecordNumber() + 1; // +1: dòng 1 = header
        ParsedCostRow row = toRow(rec, headers, rowNumber);
        if (row != null) {
          rows.add(row);
        } else {
          skipped++;
          if (skipReasons.size() < MAX_SKIP_REASONS) {
            skipReasons.add("dòng %d: thiếu order_id/sku".formatted(rowNumber));
          }
        }
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không đọc được file giá vốn.", e);
    }
    if (rows.isEmpty()) {
      throw new CostReportImportException("File không có dòng hợp lệ (thiếu order_id/sku?).");
    }
    return new ParsedCostSheet(rows, skipped, skipReasons);
  }

  /** Chuẩn hoá CSV/XLSX → text CSV, bỏ BOM; lỗi đọc XLSX → lỗi nghiệp vụ thân thiện. */
  private static String toCsvText(byte[] content) {
    try {
      return SpreadsheetBytes.toCsv(content).replace("﻿", "");
    } catch (RuntimeException e) {
      throw new CostReportImportException("Không đọc được file report (CSV/XLSX không hợp lệ).", e);
    }
  }

  private ParsedCostRow toRow(CSVRecord rec, Map<String, String> headers, int rowNumber) {
    String orderId = g(rec, headers, "S_ORDER_ID");
    String burgerSku = g(rec, headers, "BURGER_SKU");
    if (orderId.isEmpty() || burgerSku.isEmpty()) {
      return null; // không có khóa → bỏ qua
    }
    return new ParsedCostRow(
        rowNumber,
        orderId,
        g(rec, headers, "PACKAGE_ID"),
        burgerSku,
        g(rec, headers, "SUP_SKU"),
        emptyToNull(g(rec, headers, "COUNTRY")),
        emptyToNull(g(rec, headers, "S_SHIPPING_METHOD")),
        g(rec, headers, "SHIPPING_SEQ"),
        parseDecimal(g(rec, headers, "SUP_COST")),
        parseDecimal(g(rec, headers, "SUP_SHIPPING_FEE")),
        parseDecimal(g(rec, headers, "SUP_LABEL_COST")),
        parseDecimal(g(rec, headers, "SUP_TAX_COST")),
        parseDateTime(g(rec, headers, "PAYMENT_DATE")));
  }

  /**
   * Map tên cột đã CHUẨN HOÁ → tên cột thật trong file. Mỗi nơi xuất report đặt tên một kiểu
   * ({@code PAYMENT_DATE}, {@code Payment Date}, {@code payment-date}) nên phải bỏ hoa/thường và mọi
   * ký tự ngăn cách trước khi so khớp.
   */
  private static Map<String, String> headerLookup(CSVParser parser) {
    Map<String, String> lookup = new HashMap<>();
    for (String header : parser.getHeaderMap().keySet()) {
      if (header != null && !header.isBlank()) {
        lookup.putIfAbsent(normalizeHeader(header), header);
      }
    }
    return lookup;
  }

  /** Bỏ hoa/thường + mọi ký tự không phải chữ/số: {@code "Payment Date"} → {@code "paymentdate"}. */
  private static String normalizeHeader(String header) {
    return header.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  /**
   * Kiểm tra file có đúng định dạng Sale report không: phải có cột khóa {@code S_ORDER_ID} + {@code
   * BURGER_SKU}. Thiếu → ném lỗi thân thiện (FE hiện message này thay vì raw exception).
   */
  private static void validateHeaders(Map<String, String> headers) {
    if (!headers.containsKey(normalizeHeader("S_ORDER_ID"))
        || !headers.containsKey(normalizeHeader("BURGER_SKU"))) {
      throw new CostReportImportException(
          "File sai định dạng: không phải file report (thiếu cột bắt buộc S_ORDER_ID, BURGER_SKU).");
    }
  }

  /** Cột không có trong file / để trống → null (cột hiển thị, không phải khóa). */
  private static String emptyToNull(String value) {
    return value.isEmpty() ? null : value;
  }

  private static String g(CSVRecord rec, Map<String, String> headers, String name) {
    String actual = headers.get(normalizeHeader(name));
    if (actual == null || !rec.isMapped(actual)) {
      return "";
    }
    String v = rec.get(actual);
    return v == null ? "" : v.trim();
  }

  static BigDecimal parseDecimal(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return null;
    }
    t = t.replace("$", "").replace(",", "").trim();
    if (t.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(t);
    } catch (NumberFormatException e) {
      log.warn("Giá trị số không hợp lệ, bỏ qua: '{}'", raw);
      return null;
    }
  }

  /** Parse ngày đa định dạng; có giờ → LocalDateTime, chỉ ngày → atStartOfDay; không parse được → null. */
  static LocalDateTime parseDateTime(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return null;
    }
    for (DateTimeFormatter f : DATE_TIME_FORMATS) {
      try {
        return LocalDateTime.parse(t, f);
      } catch (DateTimeParseException ignored) {
        // thử format kế tiếp
      }
    }
    for (DateTimeFormatter f : DATE_ONLY_FORMATS) {
      try {
        return LocalDate.parse(t, f).atStartOfDay();
      } catch (DateTimeParseException ignored) {
        // thử format kế tiếp
      }
    }
    log.warn("Ngày không parse được, bỏ qua: '{}'", raw);
    return null;
  }
}
