package com.leadsgen.accounting.salereport.parse;

import com.leadsgen.accounting.salereport.exception.SaleReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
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
 * Parse file Sale report (CSV header 1 dòng, đọc theo TÊN cột → không phụ thuộc thứ tự). Decode
 * tolerant (file có byte non-UTF8 ở tên/địa chỉ KH — các cột không lưu) để không fail cả file.
 * Build side/addons JSON; parse ngày đa định dạng; số rỗng/"Na" → null. Dòng thiếu order_id/sku →
 * bỏ qua.
 */
@Component
public class SaleReportParser {

  private static final Logger log = LoggerFactory.getLogger(SaleReportParser.class);
  private static final String NA = "na";

  // File thực tế dùng NHIỀU định dạng ngày (ngày-trước, kiểu VN): "5/6/2026 23:59", "6/6/2026
  // 0:30",
  // "05-06-2026 00:56:48", "5-Jun-26", "04-JUN-26"... Dùng pattern khoan dung (d/M/H 1-2 chữ số) +
  // thử lần lượt. Có giờ → LocalDateTime; chỉ ngày → atStartOfDay.
  private static DateTimeFormatter fmt(String pattern) {
    return new DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern(pattern)
        .toFormatter(Locale.ENGLISH);
  }

  private static final List<DateTimeFormatter> DATE_TIME_FORMATS =
      List.of(
          fmt("d/M/yyyy H:mm:ss"),
          fmt("d/M/yyyy H:mm"),
          fmt("dd-MM-yyyy HH:mm:ss"),
          fmt("d-M-yyyy H:mm:ss"),
          fmt("d-M-yyyy H:mm"));
  private static final List<DateTimeFormatter> DATE_ONLY_FORMATS =
      List.of(
          fmt("d-MMM-yyyy"), fmt("d-MMM-yy"), fmt("d/M/yyyy"), fmt("d-M-yyyy"), fmt("dd-MM-yyyy"));

  private static final int MAX_SKIP_REASONS = 50;

  /** Parse toàn bộ file. Trả dòng hợp lệ + số/lý do dòng bỏ qua (thiếu khóa). */
  public ParsedSaleSheet parse(byte[] content) {
    // String(byte[], charset) thay byte hỏng bằng U+FFFD (không ném) → decode tolerant.
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    List<ParsedSaleRow> rows = new ArrayList<>();
    List<String> skipReasons = new ArrayList<>();
    int skipped = 0;
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            // File thực tế có thể kèm cột thừa/cột rỗng (vd file thao tác tay): cho phép cột không
            // tên để Commons CSV KHÔNG ném "A header name is missing" → tự kiểm tra cột bắt buộc
            // bên
            // dưới rồi báo lỗi thân thiện ("sai định dạng") thay vì lộ raw exception ra FE.
            .setAllowMissingColumnNames(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      validateHeaders(parser);
      for (CSVRecord rec : parser) {
        int rowNumber = (int) rec.getRecordNumber() + 1; // +1: dòng 1 = header
        ParsedSaleRow row = toRow(rec, rowNumber);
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
      throw new SaleReportImportException("Không đọc được file Sale report.", e);
    }
    if (rows.isEmpty()) {
      throw new SaleReportImportException("File không có dòng hợp lệ (thiếu order_id/sku?).");
    }
    return new ParsedSaleSheet(rows, skipped, skipReasons);
  }

  private ParsedSaleRow toRow(CSVRecord rec, int rowNumber) {
    String orderId = g(rec, "S_ORDER_ID");
    String sku = g(rec, "BURGER_SKU");
    if (orderId.isEmpty() || sku.isEmpty()) {
      return null; // không có khóa → bỏ qua
    }

    BigDecimal discount = parseDecimal(g(rec, "DISCOUNT"));
    if (discount == null) {
      discount = parseDecimal(g(rec, "FULFILL_DISCOUNT"));
    }

    return new ParsedSaleRow(
        rowNumber,
        orderId,
        g(rec, "PACKAGE_ID"),
        g(rec, "SHIPPING_SEQ"),
        sku,
        nullIfEmpty(g(rec, "BGP_FF_SKU")),
        nullIfEmpty(g(rec, "PRODUCT")),
        nullIfEmpty(gAny(rec, "S_REFERENCE_ORDER", "REF_ORDER")),
        nullIfEmpty(g(rec, "ORDER_TYPE")),
        nullIfEmpty(g(rec, "STATE")),
        nullIfEmpty(g(rec, "SELLER_ID")),
        nullIfEmpty(g(rec, "SELLER_EMAIL")),
        nullIfEmpty(g(rec, "PARTNER_NAME")),
        nullIfEmpty(g(rec, "S_SHIPPING_METHOD")),
        nullIfEmpty(g(rec, "SHIPPING_GROUP")),
        nullIfEmpty(g(rec, "COUNTRY")),
        nullIfEmpty(g(rec, "ADD_STATE")),
        nullIfEmpty(g(rec, "ZIP_CODE")),
        parseInt(g(rec, "QUANTITY")),
        nullIfEmpty(g(rec, "PLF_VERSION")),
        buildSideJson(rec),
        buildAddonsJson(rec),
        nullIfEmpty(g(rec, "S_PRODUCTION_METHOD")),
        parseDecimal(g(rec, "SELLER_PAID")),
        parseDecimal(g(rec, "BUYER_COST")),
        parseDecimal(g(rec, "BUYER_SHIPPING_FEE")),
        parseDecimal(g(rec, "TAX")),
        parseDecimal(g(rec, "BUYER_PAID")),
        discount,
        parseDateTime(g(rec, "PAYMENT_DATE")),
        parseDateTime(g(rec, "D_ORDER")),
        parseDateTime(g(rec, "D_ACCEPTED")),
        parseDateTime(g(rec, "SHIPPED_DATE")),
        parseDecimal(g(rec, "REFUND_AMOUNT")),
        parseDateTime(g(rec, "REFUND_DATE")),
        nullIfEmpty(g(rec, "PAYMENT_METHOD")),
        nullIfEmpty(g(rec, "TRANSACTION_ID")),
        nullIfEmpty(g(rec, "TRACKING_CODE")),
        nullIfEmpty(g(rec, "IOSS")),
        nullIfEmpty(g(rec, "S_PARTNER_TAX_SNAPSHOT")));
  }

  /** {@code {"front":1,"back":1,"other":0}} từ FRONT/BACK/OTHER_SIDES (số mặt in mỗi vùng). */
  private static String buildSideJson(CSVRecord rec) {
    int front = orZero(parseInt(g(rec, "FRONT")));
    int back = orZero(parseInt(g(rec, "BACK")));
    int other = orZero(parseInt(g(rec, "OTHER_SIDES")));
    return "{\"front\":%d,\"back\":%d,\"other\":%d}".formatted(front, back, other);
  }

  /**
   * {@code {"PRIORITY":bool,"SCAN_LABEL":bool}}. PRIORITY khi S_PRODUCTION_METHOD='priority';
   * SCAN_LABEL khi SCANLABEL='ProActive Tracking' hoặc S_ADDITIONAL_SERVICE chứa "scan_label" /
   * "proactive" — 2 cột cùng ghi thì vẫn là MỘT cờ, phí ProActive chỉ tính 1 lần.
   *
   * <p>Kèm theo các dịch vụ cộng thêm khác đọc từ S_ADDITIONAL_SERVICE (Gift Message, Packing Slip,
   * Sticker…) — mỗi dịch vụ 1 key {@code true}, tên key khớp bảng giá (xem {@link
   * AdditionalServiceParser}). ProActive KHÔNG sinh key riêng ở đó: cờ SCAN_LABEL đã gánh, tách ra
   * sẽ thu 2 lần.
   */
  private static String buildAddonsJson(CSVRecord rec) {
    boolean priority = "priority".equalsIgnoreCase(g(rec, "S_PRODUCTION_METHOD"));
    String scan = g(rec, "SCANLABEL").toLowerCase(Locale.ROOT);
    String rawAdditional = g(rec, "S_ADDITIONAL_SERVICE");
    String additional = rawAdditional.toLowerCase(Locale.ROOT);
    boolean scanLabel =
        scan.contains("proactive")
            || additional.contains("scan_label")
            || additional.contains("proactive");
    boolean orderWithLabel = additional.contains("order_with_label");
    StringBuilder json =
        new StringBuilder(
            "{\"PRIORITY\":%b,\"SCAN_LABEL\":%b,\"ORDER_WITH_LABEL\":%b"
                .formatted(priority, scanLabel, orderWithLabel));
    for (String key : AdditionalServiceParser.parseKeys(rawAdditional)) {
      json.append(",\"").append(key).append("\":true");
    }
    return json.append('}').toString();
  }

  // ----- helpers -----

  /**
   * Kiểm tra file có đúng định dạng Sale report không: phải có cột khóa {@code S_ORDER_ID} + {@code
   * BURGER_SKU}. Thiếu → ném lỗi thân thiện (FE hiện message này thay vì raw exception). Bắt sớm
   * tại đây để không nhầm file (vd file thao tác tay/báo cáo) với file export hệ thống.
   */
  private static void validateHeaders(CSVParser parser) {
    Map<String, Integer> headers = parser.getHeaderMap();
    if (!hasHeader(headers, "S_ORDER_ID") || !hasHeader(headers, "BURGER_SKU")) {
      throw new SaleReportImportException(
          "File sai định dạng: không phải file Sale report (thiếu cột bắt buộc S_ORDER_ID,"
              + " BURGER_SKU).");
    }
  }

  private static boolean hasHeader(Map<String, Integer> headers, String expected) {
    String normalized = expected.toLowerCase(Locale.ROOT);
    return headers.keySet().stream()
        .anyMatch(h -> h != null && h.trim().toLowerCase(Locale.ROOT).equals(normalized));
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  /**
   * Giá trị của cột ĐẦU TIÊN có dữ liệu trong danh sách tên. Dùng khi cùng một thông tin nhưng mỗi
   * nguồn đặt tên khác nhau: file export tay ghi {@code S_REFERENCE_ORDER}, query Oracle đổi tên
   * thành {@code REF_ORDER} — đọc cả hai để không phải chọn một nguồn.
   */
  private static String gAny(CSVRecord rec, String... names) {
    for (String name : names) {
      String value = g(rec, name);
      if (!value.isEmpty()) {
        return value;
      }
    }
    return "";
  }

  private static String nullIfEmpty(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  private static int orZero(Integer v) {
    return v == null ? 0 : v;
  }

  static Integer parseInt(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return null;
    }
    try {
      return Integer.valueOf(t);
    } catch (NumberFormatException e) {
      return null;
    }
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

  /** Parse ngày đa định dạng: "dd-MM-yyyy HH:mm:ss" rồi "dd-MMM-yy" (date-only → atStartOfDay). */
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
