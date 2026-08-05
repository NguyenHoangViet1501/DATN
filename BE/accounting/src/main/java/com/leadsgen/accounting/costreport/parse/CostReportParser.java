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
 * Parse file Sale report cho đối soát giá vốn — đọc theo TÊN cột (không phụ thuộc thứ tự), chỉ giữ
 * các cột phục vụ giá vốn. Decode tolerant (file có byte non-UTF8 ở cột khác không ảnh hưởng). Số
 * rỗng/"Na" → null. Dòng thiếu order_id/sku → bỏ qua.
 *
 * <p>Hỗ trợ ĐỒNG THỜI 2 định dạng file, nhận diện qua tên cột (xem {@link #ALIASES}):
 *
 * <ul>
 *   <li><b>CŨ</b> — {@code S_ORDER_ID}, {@code BURGER_SKU}, {@code SUP_COST}…
 *   <li><b>MỚI</b> — {@code Order ID}, {@code BG SKU}, {@code Supplier Cost}…
 * </ul>
 *
 * <p>Cột "ai trả phí ship" ({@code Shipping Paid By} ở file mới, {@code S_SHIPPING_PAID_BY} ở file
 * cũ) quyết định có lấy phí ship BÊN CMS vào đối soát hay không — luật giống nhau cho cả 2 định
 * dạng: lấy khi ô RỖNG hoặc {@code PARTNER}. Dòng khác VẪN ĐƯỢC LƯU và vẫn đối soát base/label/tax;
 * phí ship bên XƯỞNG cũng vẫn được đối soát (chỉ bên CMS bị bỏ). File không có cột này → lấy phí
 * ship như trước.
 */
@Component
public class CostReportParser {

  private static final Logger log = LoggerFactory.getLogger(CostReportParser.class);
  private static final String NA = "na";
  private static final int MAX_SKIP_REASONS = 50;

  /**
   * Tên cột định dạng MỚI tương ứng với tên cột cũ. Chỉ khai những cột mà {@link #normalizeHeader}
   * KHÔNG tự khớp được: {@code PACKAGE_ID}/{@code Package ID}, {@code SUP_SKU}/{@code Sup SKU},
   * {@code COUNTRY}, {@code PAYMENT_DATE}/{@code Payment Date}, {@code SHIPPING_SEQ}/{@code
   * Shipping Seq} đã tự khớp sau khi bỏ dấu ngăn cách nên không cần alias.
   */
  private static final Map<String, List<String>> ALIASES =
      Map.of(
          "S_ORDER_ID", List.of("Order ID"),
          // Ngày TẠO đơn / ngày DUYỆT đơn: file cũ D_ORDER / D_ACCEPTED, file mới đặt tên hoàn toàn
          // khác ("Created Date" / "Date Accepted") nên normalizeHeader không tự khớp được.
          "D_ORDER", List.of("Created Date"),
          "D_ACCEPTED", List.of("Date Accepted"),
          "BURGER_SKU", List.of("BG SKU"),
          "S_SHIPPING_METHOD", List.of("Shipping Method"),
          "SUP_COST", List.of("Supplier Cost"),
          "SUP_SHIPPING_FEE", List.of("Supplier Shipping Fee"),
          "SUP_LABEL_COST", List.of("Supplier Label Cost"),
          "SUP_TAX_COST", List.of("Supplier Tax Cost"));

  /**
   * Cột "ai trả phí ship". Hai định dạng đặt tên khác nhau nhưng LUẬT GIỐNG NHAU: chỉ {@code
   * PARTNER} mới tính phí ship vào đối soát.
   */
  private static final String SHIPPING_PAID_BY_NEW = "Shipping Paid By";

  private static final String SHIPPING_PAID_BY_OLD = "S_SHIPPING_PAID_BY";

  private static final String PAID_BY_PARTNER = "PARTNER";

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
    int shipExcluded = 0;
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      Map<String, String> headers = headerLookup(parser);
      validateHeaders(headers);
      // Tra cột paid-by 1 LẦN (tên khác nhau giữa 2 định dạng, luật thì giống). Không có cột nào →
      // tính ship như trước (file cũ chưa bổ sung cột).
      String paidByColumn = paidByColumn(headers);
      for (CSVRecord rec : parser) {
        int rowNumber = (int) rec.getRecordNumber() + 1; // +1: dòng 1 = header
        String paidBy = paidByValue(rec, paidByColumn);
        boolean countShip = countShippingFee(paidBy);
        ParsedCostRow row = toRow(rec, headers, rowNumber, paidBy, countShip);
        if (row == null) {
          skipped++;
          if (skipReasons.size() < MAX_SKIP_REASONS) {
            skipReasons.add("dòng %d: thiếu order_id/sku".formatted(rowNumber));
          }
          continue;
        }
        rows.add(row);
        if (!countShip) {
          shipExcluded++;
        }
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không đọc được file giá vốn.", e);
    }
    if (rows.isEmpty()) {
      throw new CostReportImportException("File không có dòng hợp lệ (thiếu order_id/sku?).");
    }
    return new ParsedCostSheet(rows, skipped, skipReasons, shipExcluded);
  }

  /**
   * Tên cột paid-by thật trong file: thử tên định dạng mới rồi tên định dạng cũ; không có → null.
   */
  private static String paidByColumn(Map<String, String> headers) {
    String actual = resolveHeader(headers, SHIPPING_PAID_BY_NEW);
    return actual != null ? actual : resolveHeader(headers, SHIPPING_PAID_BY_OLD);
  }

  /** Giá trị paid-by của 1 dòng; file không có cột → null. */
  private static String paidByValue(CSVRecord rec, String column) {
    if (column == null || !rec.isMapped(column)) {
      return null;
    }
    String v = rec.get(column);
    return v == null ? null : v.trim();
  }

  /**
   * Quy giá trị paid-by ra cờ "tính phí ship vào đối soát". Luật GIỐNG NHAU cho cả 2 định dạng:
   * TÍNH ship khi ô paid-by RỖNG hoặc bằng {@code PARTNER}; mọi giá trị khác
   * (GORI/SELLER/EASYPOST…) đều KHÔNG tính.
   *
   * <p>Ô rỗng = report không ghi nhận bên nào khác trả ship, nên phần ship vẫn thuộc về mình → phải
   * đối soát; bỏ qua sẽ làm hụt số. File KHÔNG có cột paid-by ({@code paidBy == null}) cũng tính
   * ship, để file cũ chưa bổ sung cột giữ nguyên kết quả đối soát như trước.
   *
   * <p>Public vì THU HỒI lịch sử bổ sung cũng phải suy lại cờ này từ paid-by cũ — luật phải nằm 1
   * chỗ, không chép lại.
   */
  public static boolean countShippingFee(String paidBy) {
    return paidBy == null || paidBy.isBlank() || PAID_BY_PARTNER.equalsIgnoreCase(paidBy);
  }

  /** Chuẩn hoá CSV/XLSX → text CSV, bỏ BOM; lỗi đọc XLSX → lỗi nghiệp vụ thân thiện. */
  private static String toCsvText(byte[] content) {
    try {
      return SpreadsheetBytes.toCsv(content).replace("﻿", "");
    } catch (RuntimeException e) {
      throw new CostReportImportException("Không đọc được file report (CSV/XLSX không hợp lệ).", e);
    }
  }

  private ParsedCostRow toRow(
      CSVRecord rec,
      Map<String, String> headers,
      int rowNumber,
      String shippingPaidBy,
      boolean countShippingFee) {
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
        // Trạng thái đơn — cột STATE ở CẢ hai định dạng file. Giữ NGUYÊN VĂN, không chuẩn hoá
        // (report ghi sai chính tả "not proccesed" thì cột này cũng phải ra đúng như file).
        emptyToNull(g(rec, headers, "STATE")),
        // 5 cột chỉ để hiển thị/xuất file. Tên 2 định dạng chỉ khác hoa/thường và dấu ngăn cách
        // (OTHER_SIDES ↔ "Other Sides") nên normalizeHeader tự khớp, không cần alias.
        parseInteger(g(rec, headers, "QUANTITY")),
        parseInteger(g(rec, headers, "SIDE")),
        parseInteger(g(rec, headers, "FRONT")),
        parseInteger(g(rec, headers, "BACK")),
        parseInteger(g(rec, headers, "OTHER_SIDES")),
        emptyToNull(g(rec, headers, "COUNTRY")),
        emptyToNull(g(rec, headers, "S_SHIPPING_METHOD")),
        g(rec, headers, "SHIPPING_SEQ"),
        parseDecimal(g(rec, headers, "SUP_COST")),
        parseDecimal(g(rec, headers, "SUP_SHIPPING_FEE")),
        parseDecimal(g(rec, headers, "SUP_LABEL_COST")),
        parseDecimal(g(rec, headers, "SUP_TAX_COST")),
        parseDateTime(g(rec, headers, "PAYMENT_DATE")),
        // Ngày tạo đơn (chỉ lưu để đối chiếu) và ngày DUYỆT đơn — import invoice theo tháng lọc
        // theo
        // ngày duyệt. Cả hai đều không tham gia phép tính đối soát.
        parseDateTime(g(rec, headers, "D_ORDER")),
        parseDateTime(g(rec, headers, "D_ACCEPTED")),
        emptyToNull(shippingPaidBy == null ? "" : shippingPaidBy),
        countShippingFee);
  }

  /**
   * Map tên cột đã CHUẨN HOÁ → tên cột thật trong file. Mỗi nơi xuất report đặt tên một kiểu
   * ({@code PAYMENT_DATE}, {@code Payment Date}, {@code payment-date}) nên phải bỏ hoa/thường và
   * mọi ký tự ngăn cách trước khi so khớp.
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

  /**
   * Bỏ hoa/thường + mọi ký tự không phải chữ/số: {@code "Payment Date"} → {@code "paymentdate"}.
   */
  private static String normalizeHeader(String header) {
    return header.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  /**
   * Kiểm tra file có đúng định dạng Sale report không: phải có cột khóa order id + BG SKU theo MỘT
   * trong hai định dạng (cũ {@code S_ORDER_ID}/{@code BURGER_SKU}, mới {@code Order ID}/{@code BG
   * SKU}). Thiếu → ném lỗi thân thiện (FE hiện message này thay vì raw exception).
   */
  private static void validateHeaders(Map<String, String> headers) {
    if (resolveHeader(headers, "S_ORDER_ID") == null
        || resolveHeader(headers, "BURGER_SKU") == null) {
      throw new CostReportImportException(
          "File sai định dạng: không phải file report (thiếu cột bắt buộc S_ORDER_ID + BURGER_SKU"
              + " của file cũ, hoặc Order ID + BG SKU của file mới).");
    }
  }

  /**
   * Tên cột THẬT trong file cho {@code name}: thử tên chuẩn (định dạng cũ) trước, rồi tới các bí
   * danh của định dạng mới. Trả null khi file không có cột nào khớp.
   */
  private static String resolveHeader(Map<String, String> headers, String name) {
    String actual = headers.get(normalizeHeader(name));
    if (actual != null) {
      return actual;
    }
    for (String alias : ALIASES.getOrDefault(name, List.of())) {
      actual = headers.get(normalizeHeader(alias));
      if (actual != null) {
        return actual;
      }
    }
    return null;
  }

  /** Cột không có trong file / để trống → null (cột hiển thị, không phải khóa). */
  private static String emptyToNull(String value) {
    return value.isEmpty() ? null : value;
  }

  private static String g(CSVRecord rec, Map<String, String> headers, String name) {
    String actual = resolveHeader(headers, name);
    if (actual == null || !rec.isMapped(actual)) {
      return "";
    }
    String v = rec.get(actual);
    return v == null ? "" : v.trim();
  }

  /** Số tiền của report; số âm dạng kế toán "($0.50)" → -0.50 (xem {@link CostAmounts}). */
  static BigDecimal parseDecimal(String raw) {
    return CostAmounts.parse(raw);
  }

  /**
   * Số đếm nguyên (quantity/side/front/back/other sides). Rỗng/"Na"/không phải số → null. XLSX qua
   * {@code DataFormatter} có thể ra "1.00" nên dùng {@link CostAmounts} rồi cắt phần thập phân.
   */
  static Integer parseInteger(String raw) {
    BigDecimal value = CostAmounts.parse(raw);
    return value == null ? null : value.intValue();
  }

  /**
   * Parse ngày đa định dạng; có giờ → LocalDateTime, chỉ ngày → atStartOfDay; không parse được →
   * null.
   */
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
