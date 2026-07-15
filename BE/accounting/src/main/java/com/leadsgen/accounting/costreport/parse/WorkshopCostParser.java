package com.leadsgen.accounting.costreport.parse;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parse file XƯỞNG trả về (template) cho đối soát giá vốn — đọc theo TÊN cột (không phụ thuộc thứ
 * tự). Cột bắt buộc: PackageID. Lấy thêm: Base cost, Shipping fee, Label fee, Tax, Total amount,
 * Invoice no., Partner. Trả map theo {@code PackageID} (khớp report). Dòng TRÙNG PackageID → CỘNG
 * TỔNG base/ship/label/tax/total (1 package nhiều item), Partner/Invoice giữ giá trị đầu; để so
 * tổng-xưởng-package với tổng-CMS-package.
 */
@Component
public class WorkshopCostParser {

  private static final Logger log = LoggerFactory.getLogger(WorkshopCostParser.class);
  private static final String NA = "na";

  /**
   * Parse file xưởng → {@link ParsedWorkshopSheet}: map PackageID → dòng (giữ dòng đầu khi trùng) +
   * danh sách PackageID trùng có ≥2 Invoice no. khác nhau. Thiếu cột PackageID → ném lỗi thân
   * thiện.
   */
  public ParsedWorkshopSheet parse(byte[] content) {
    String text = toCsvText(content);
    Map<String, ParsedWorkshopRow> out = new LinkedHashMap<>();
    // PackageID → các invoice phân biệt (theo thứ tự xuất hiện) để phát hiện 1 package nhiều
    // invoice.
    Map<String, Set<String>> invoicesByPackage = new LinkedHashMap<>();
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
    // Gộp nhiều dòng cùng PackageID → cộng tổng base/ship/total (1 package nhiều item).
    Map<String, PkgAcc> accByPackage = new LinkedHashMap<>();
    try (Reader reader = new StringReader(text);
        CSVParser parser = CSVParser.parse(reader, fmt)) {
      validateHeaders(parser);
      for (CSVRecord rec : parser) {
        String packageId = g(rec, "PackageID");
        if (packageId.isEmpty()) {
          continue; // không có khóa → bỏ qua
        }
        String invoiceNo = nullIfEmpty(g(rec, "Invoice no."));
        accByPackage
            .computeIfAbsent(packageId, PkgAcc::new)
            .add(
                nullIfEmpty(g(rec, "Partner")),
                parseDecimal(g(rec, "Base cost")),
                parseDecimal(g(rec, "Shipping fee")),
                parseDecimal(g(rec, "Label fee")),
                parseDecimal(g(rec, "Tax")),
                parseDecimal(g(rec, "Total amount")),
                invoiceNo);
        if (invoiceNo != null) {
          invoicesByPackage.computeIfAbsent(packageId, k -> new LinkedHashSet<>()).add(invoiceNo);
        }
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không đọc được file xưởng (template).", e);
    }
    accByPackage.forEach((pkg, acc) -> out.put(pkg, acc.toRow()));
    // Conflict = package có ≥2 invoice khác nhau trong cùng file (đã đối soát với invoice khác).
    Map<String, List<String>> conflictInvoices = new LinkedHashMap<>();
    invoicesByPackage.forEach(
        (pkg, invoices) -> {
          if (invoices.size() > 1) {
            conflictInvoices.put(pkg, new ArrayList<>(invoices));
          }
        });
    return new ParsedWorkshopSheet(out, conflictInvoices);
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

  /** Bộ cộng dồn 1 package: cộng tổng base/ship/total; Partner/Invoice giữ giá trị đầu (khác null). */
  private static final class PkgAcc {
    private final String packageId;
    private String partner;
    private String invoiceNo;
    private BigDecimal baseCost;
    private BigDecimal shippingFee;
    private BigDecimal labelFee;
    private BigDecimal taxCost;
    private BigDecimal totalAmount;

    PkgAcc(String packageId) {
      this.packageId = packageId;
    }

    void add(
        String partner,
        BigDecimal base,
        BigDecimal ship,
        BigDecimal label,
        BigDecimal tax,
        BigDecimal total,
        String invoiceNo) {
      if (this.partner == null) {
        this.partner = partner;
      }
      if (this.invoiceNo == null) {
        this.invoiceNo = invoiceNo;
      }
      this.baseCost = addNullable(this.baseCost, base);
      this.shippingFee = addNullable(this.shippingFee, ship);
      this.labelFee = addNullable(this.labelFee, label);
      this.taxCost = addNullable(this.taxCost, tax);
      this.totalAmount = addNullable(this.totalAmount, total);
    }

    ParsedWorkshopRow toRow() {
      return new ParsedWorkshopRow(
          packageId, partner, baseCost, shippingFee, labelFee, taxCost, totalAmount, invoiceNo);
    }
  }

  /** Cộng 2 số, giữ null nếu cả hai đều null (để tổng giữ "—" khi mọi dòng đều rỗng). */
  private static BigDecimal addNullable(BigDecimal sum, BigDecimal value) {
    if (value == null) {
      return sum;
    }
    return sum == null ? value : sum.add(value);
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
