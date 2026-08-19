package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.LineCorrection;
import com.leadsgen.accounting.reconciliation.exception.ReconciliationException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
 * Parse file "đơn chưa khớp" mà kế toán đã sửa lại số tự tính (Base/Ship/Tax/Scan tính). Cột header
 * KHỚP đúng với file export ({@code exportResultsCsv}). Khóa dòng = Order ID + Package + Ship seq +
 * SKU. Ô số để trống → null (không sửa cột đó).
 */
@Component
public class ReconciliationCorrectionParser {

  private static final Logger log = LoggerFactory.getLogger(ReconciliationCorrectionParser.class);

  private static final String COL_ORDER = "Order ID";
  private static final String COL_PACKAGE = "Package";
  private static final String COL_SEQ = "Ship seq";
  private static final String COL_SKU = "SKU";
  private static final String COL_SHIP = "Ship (tính)";
  // Sửa TIER ngay trên cột "Seller tier" của file xuất: đổi giá trị khác tier đang lưu = yêu cầu
  // tính lại đơn theo tier mới (service so sánh với tier snapshot để biết có đổi hay không).
  private static final String COL_TIER = "Seller tier";
  private static final String COL_NOTE = "Ghi chú";
  // Tax SỬA = tax TỔNG (VAT + phụ phí). File mới tách cột: đọc "Tổng tax (tính)"; KHÔNG đọc "Tax VAT
  // (tính)"/"Tax nhập khẩu (tính)" (chỉ hiển thị). File cũ chỉ có "Tax (tính)" = tax tổng → fallback.
  private static final List<String> COL_TAX = List.of("Tổng tax (tính)", "Tax (tính)");
  // Base SỬA = base TỔNG (đã gồm phí in). File mới gọi "Tổng base tính"; cột "Base (tính)" trong
  // file
  // mới là base THUẦN (chỉ hiển thị) → KHÔNG đọc làm base sửa. File cũ chỉ có "Base (tính)" = base
  // tổng → fallback. Lấy theo header CÓ MẶT đầu tiên (kể cả ô trống) để không nhầm sang base thuần.
  private static final List<String> COL_BASE = List.of("Tổng base tính", "Base (tính)");
  // Scan đổi nhãn "Scan (tính)" → "ProActive (tính)"; nhận cả 2 để tương thích file cũ.
  private static final List<String> COL_SCAN = List.of("ProActive (tính)", "Scan (tính)");
  // Discount SỬA: số TUYỆT ĐỐI (5 = 5 đô), KHÔNG phải phần trăm — đúng ngữ nghĩa cột DISCOUNT của
  // sale report. Điền ô này = yêu cầu tính lại đơn với discount mới (như lúc import), không phải ghi
  // đè một ô số.
  private static final String COL_DISCOUNT = "Discount";

  public List<LineCorrection> parse(byte[] content) {
    String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    List<LineCorrection> out = new ArrayList<>();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      validateHeaders(parser);
      for (CSVRecord rec : parser) {
        String orderId = g(rec, COL_ORDER);
        if (orderId.isEmpty()) {
          continue;
        }
        out.add(
            new LineCorrection(
                orderId,
                g(rec, COL_PACKAGE),
                g(rec, COL_SEQ),
                g(rec, COL_SKU),
                parseAmount(gByHeader(rec, COL_BASE)),
                parseAmount(g(rec, COL_SHIP)),
                parseAmount(gByHeader(rec, COL_TAX)),
                parseAmount(gByHeader(rec, COL_SCAN)),
                parseDiscount(g(rec, COL_DISCOUNT)),
                parseTier(g(rec, COL_TIER)),
                emptyToNull(g(rec, COL_NOTE))));
      }
    } catch (IOException e) {
      throw new ReconciliationException("Không đọc được file sửa đối soát.", e);
    }
    return out;
  }

  private static void validateHeaders(CSVParser parser) {
    Map<String, Integer> headers = parser.getHeaderMap();
    if (!hasHeader(headers, COL_ORDER) || !hasHeader(headers, COL_SKU)) {
      throw new ReconciliationException(
          "File sửa đối soát phải có ít nhất các cột: Order ID, SKU (xuất từ nút \"Xuất đơn chưa khớp\").");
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
   * Đọc theo danh sách tên ưu tiên: lấy giá trị của HEADER CÓ MẶT đầu tiên (kể cả ô trống) — KHÔNG
   * fallback khi ô trống, tránh đọc nhầm cột khác (vd file mới có cả "Tổng base tính" lẫn "Base
   * (tính)": phải đọc đúng "Tổng base tính" dù trống, không rớt sang base thuần).
   */
  private static String gByHeader(CSVRecord rec, List<String> names) {
    for (String name : names) {
      if (rec.isMapped(name)) {
        String v = rec.get(name);
        return v == null ? "" : v.trim();
      }
    }
    return "";
  }

  private static String emptyToNull(String s) {
    return s == null || s.isEmpty() ? null : s;
  }

  /** Seller tier (0..6). Trống/không phải số → null (không đọc tier). Ngoài 0..6 → ném lỗi rõ ràng. */
  private static Integer parseTier(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty()) {
      return null;
    }
    int tier;
    try {
      tier = Integer.parseInt(t);
    } catch (NumberFormatException e) {
      throw new ReconciliationException("Seller tier không phải số nguyên: '" + raw + "'.");
    }
    if (tier < 0 || tier > 6) {
      throw new ReconciliationException("Seller tier phải trong 0..6: '" + raw + "'.");
    }
    return tier;
  }

  /**
   * Discount sửa tay: SỐ TIỀN tuyệt đối, cùng ngữ nghĩa cột DISCOUNT của sale report (ô ghi 5 =
   * giảm 5 đô, KHÔNG phải 5%). Ô có dấu {@code %} bị CHẶN kèm thông báo rõ thay vì lặng lẽ bỏ qua —
   * người nhập đang hiểu sai đơn vị thì phải biết ngay, chứ không thì đơn được tính lại với discount
   * 0 mà tưởng đã giảm 5%.
   */
  private static BigDecimal parseDiscount(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.contains("%")) {
      throw new ReconciliationException(
          "Discount phải là SỐ TIỀN, không phải phần trăm: '"
              + raw
              + "'. Ví dụ giảm 5 đô thì ghi 5 (đúng như cột Discount của sale report).");
    }
    return parseAmount(t);
  }

  private static BigDecimal parseAmount(String raw) {
    String t = raw == null ? "" : raw.trim().replace("$", "").replace(",", "");
    if (t.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(t);
    } catch (NumberFormatException e) {
      log.warn("Giá trị tiền không hợp lệ trong file sửa đối soát, bỏ qua ô: '{}'", raw);
      return null;
    }
  }
}
