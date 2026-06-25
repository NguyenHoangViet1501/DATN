package com.leadsgen.accounting.costreport.parse;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parse file XƯỞNG trả về (template) cho đối soát giá vốn — đọc theo TÊN cột (không phụ thuộc thứ
 * tự). Cột bắt buộc: PackageID. Lấy thêm: Base cost, Shipping fee, Total amount, Invoice no.,
 * Partner. Trả map theo {@code PackageID} (khớp report). Dòng trùng PackageID → giữ dòng đầu.
 */
@Component
public class WorkshopCostParser {

  private static final Logger log = LoggerFactory.getLogger(WorkshopCostParser.class);
  private static final String NA = "na";

  /** Parse file xưởng → map PackageID → dòng. Thiếu cột PackageID → ném lỗi thân thiện. */
  public Map<String, ParsedWorkshopRow> parse(byte[] content) {
    String text = toCsvText(content);
    Map<String, ParsedWorkshopRow> out = new LinkedHashMap<>();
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
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      validateHeaders(parser);
      for (CSVRecord rec : parser) {
        String packageId = g(rec, "PackageID");
        if (packageId.isEmpty()) {
          continue; // không có khóa → bỏ qua
        }
        out.putIfAbsent(
            packageId,
            new ParsedWorkshopRow(
                packageId,
                nullIfEmpty(g(rec, "Partner")),
                parseDecimal(g(rec, "Base cost")),
                parseDecimal(g(rec, "Shipping fee")),
                parseDecimal(g(rec, "Total amount")),
                nullIfEmpty(g(rec, "Invoice no."))));
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không đọc được file xưởng (template).", e);
    }
    return out;
  }

  /** Chuẩn hoá CSV/XLSX → text CSV, bỏ BOM; lỗi đọc XLSX → lỗi nghiệp vụ thân thiện. */
  private static String toCsvText(byte[] content) {
    try {
      return SpreadsheetBytes.toCsv(content).replace("﻿", "");
    } catch (RuntimeException e) {
      throw new CostReportImportException("Không đọc được file xưởng (CSV/XLSX không hợp lệ).", e);
    }
  }

  private static void validateHeaders(CSVParser parser) {
    Map<String, Integer> headers = parser.getHeaderMap();
    if (!hasHeader(headers, "PackageID")) {
      throw new CostReportImportException(
          "File xưởng sai định dạng: thiếu cột bắt buộc PackageID.");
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

  private static String nullIfEmpty(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  private static BigDecimal parseDecimal(String raw) {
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
      log.warn("Giá trị số file xưởng không hợp lệ, bỏ qua: '{}'", raw);
      return null;
    }
  }
}
